"""Open food facts: turns a product into a FoodOut

https://world.openfoodfacts.org/
Data © Open Food Facts contributors, ODbL licence: the app shows the attribution.
"""

# only the fields we use: the full products is ten times bigger
from locale import normalize
import logging
import math
import re
from typing import Any

import httpx
from pytest import Session

from app.schemas.foods import FoodOut, Per100g
from backend.app.config import Settings
from backend.app.db import now_ms
from backend.app.models import FoodCache

log = logging.getLogger("forza.off")

FIELDS = ",".join([
    "code", "product_name", "product_name_it", "product_name_en", "generic_name", "brands",
    "nutriments", "serving_quantity", "serving_quantity_unit", "serving_size",
    "image_front_url", "image_url",
])

_KJ_PER_KCAL = 4.184
_SALT_PER_SODIUM = 2.5
_SERVING_G_RE = re.compile(r"(\d+(?:[.,]\d+)?)\s*(?:g|gr|ml)\b", re.IGNORECASE)

class OffUnavailable(Exception):
    """Open Food Facts can't be reached or sent something that isn't JSON"""

def _num(value: Any, upper: float = 100.0) -> float | None:
    """A number between 0 and upper, or None. OFF has strings, negatives and NaN too"""
    if value is None or isinstance(value, bool):
        return None
    if isinstance(value, str):
        value = value.strip().replace(",", ".")
    try:
        f = float(value)
    except (TypeError, ValueError):
        return None
    if not math.isfinite(f) or f < 0 or f > upper:
        return None
    return round(f, 2)

def _str(value: Any, max_len: int = 120) -> str | None:
    if not isinstance(value, str):
        return None
    v = " ".join(value.split())
    return v[:max_len] if v else None

def _kcal(n: dict[str, Any]) -> float | None:
    kcal = _num(n.get("energy-kcal_100g"), 1000)
    if kcal is not None:
        return kcal
    # some products only have kJ
    kj = n.get("energy-kj_100g")
    if kj is None and str(n.get("energy_unit", "kJ")).lower().strip() == "kj":
        kj = n.get("energy_100g")
    kj_f = _num(kj, 1000 * _KJ_PER_KCAL)
    return round(kj_f / _KJ_PER_KCAL, 2) if kj_f is not None else None

def _salt(n: dict[str, Any]) -> float | None:
    salt = _num(n.get("salt_100g"))
    if salt is not None:
        return salt
    sodium = _num(n.get("sodium_100g"))
    return _num(sodium * _SALT_PER_SODIUM) if sodium is not None else None

def _serving_g(p: dict[str, Any]) -> float | None:
    unit = str(p.get("serving_quantity_unit") or "g").strip().lower()
    qty = p.get("serving_quantity")
    if qty not in (None, "") and unit in ("g", "ml"):
        v = _num(qty, 5000)
        if v:
            return v
    # otherwise from the text (f.e. "3 biscuits (28g)")
    size = p.get("serving_size")
    if isinstance(size, str):
        m = _SERVING_G_RE.search(size)
        if m:
            v = _num(m.group(1), 5000)
            if v:
                return v
    return None

def normalize_product(p: dict[str, Any], ean: str | None = None) -> FoodOut:
    # the code we asked for is already validated, the one from OFF is not
    code = str(ean or p.get("code") or "")
    n = p.get("nutriments") or {}
    if not isinstance(n, dict):
        n = {}
    brands = p.get("brands")
    if isinstance(brands, list): # the search API sends a list, sometimes tagged ("xx:Barilla")
        first = next((re.sub(r"^[a-z]{2}:", "", b) for b in brands if isinstance(b, str) and b.strip()), None)
    else:
        first = (_str(brands, 500) or "").split(",")[0]
    nome = (_str(p.get("product_name_it")) or _str(p.get("product_name"))
            or _str(p.get("product_name_en")) or _str(p.get("generic_name")) or f"Prodotto {code}")
    immagine = _str(p.get("image_front_url"), 500) or _str(p.get("image_url"), 500)
    if immagine and not immagine.startswith("https://"):
        immagine = None
    return FoodOut(
        ean = code, nome = nome, marca = _str(first),
        per100g=Per100g(
            kcal = _kcal(n),
            proteine = _num(n.get("proteins_100g")),
            carbo = _num(n.get("carbohydrates_100g")),
            zuccheri = _num(n.get("sugars_100g")),
            grassi = _num(n.get("fat_100g")),
            saturi = _num(n.get("saturated-fat_100g")),
            fibre = _num(n.get("fiber_100g")),
            sale = _salt(n),
        ),
        porzione_g = _serving_g(p),
        immagine = immagine,
    )


class OffClient:
    def __init__(self, settings: Settings, transport: httpx.BaseTransport | None = None) -> None:
        # transport: the tests pass a fake one, so they never call the real OFF
        self._http = httpx.Client(
            base_url = settings.off_base_url,
            timeout = httpx.Timeout(settings.off_timeout_s, connect = min(5.0, settings.off_timeout_s)),
            header = { "User-Agent": settings.off_user_agent, "Accept": "application/json" },
            transport = transport,
            follow_redirects = True,
        )
        self._search_url = settings.off_search_url.rstrip("/") + "/search"
        # in ms
        self._ttl_ms = settings.off_cache_ttl_days * 24 * 3600 * 1000
        self._neg_ttl_ms = settings.off_negative_cache_ttl_hours * 3600 * 1000
        
    def close(self) -> None:
        self._http.close()
        
    def _get_json(self, url: str, params: dict[str, str]) -> tuple[int, Any]:
        try:
            r = self._http.get(url, params = params)
        except httpx.HTTPError as exc:
            log.warning("Open Food Facts not reachable: %s", exc)
            raise OffUnavailable(str(exc)) from exc
        if r.status_code == 404:
            return 404, None
        if r.status_code != 200:
            raise OffUnavailable(f"HTTP { r.status_code }")
        try:
            return 200, r.json()
        except ValueError as exc:
            raise OffUnavailable("invalid JSON") from exc
        
    def _cached(self, db: Session, key: str) -> tuple[FoodCache | None, bool]:
        """(row, still fresh). 'Not found' expires sooner: someone may add the product to OFF"""
        row = db.get(FoodCache, key)
        if row is None:
            return None, False
        ttl = self._ttl_ms if row.found else self._neg_ttl_ms
        return row, now_ms() - row.fetched_at < ttl
    
    @staticmethod
    def _store(db: Session, key: str, found: bool, payload: Any) -> None:
        row = db.get(FoodCache, key)
        if row is None:
            db.add(FoodCache(key = key, found = found, payload = payload, fetched_at = now_ms()))
        else:
            row.found, row.payload, row.fetched_at = found, payload, now_ms()
        db.commit()
        
    def barcode(self, db: Session, ean: str) -> FoodOut | None:
        key = f"barcode:{ean}"
        row, fresh = self._cached(db, key)
        if row is not None and fresh:
            return FoodOut.model_validate(row.payload) if row.found else None
        try:
            status, body = self._get_json(f"/api/v2/product/{ean}.json", {"fields": FIELDS})
        except OffUnavailable:
            if row is not None: # old data is better than no data
                return FoodOut.model_validate(row.payload) if row.found else None
            raise
        product = body.get("product") if isinstance(body, dict) else None
        if status == 404 or not isinstance(product, dict) or body.get("status") in (0, "0"):
            self._store(db, key, False, None)
            return None
        food = normalize_product(product, ean)
        self._store(db, key, True, food.model_dump(mode = "json"))
        return food
    
    def search(self, db: Session, query: str, page: int, page_size: int = 20) -> list[FoodOut]:
        key = f"search:{page}:{query}"[:160]
        row, fresh = self._cached(db, key)
        if row is not None and fresh:
            return [FoodOut.model_validate(x) for x in row.payload["risultati"]]
        params = {"q": query, "page": str(page), "page_size": str(page_size), "fields": FIELDS, "langs": "it,en"}
        
        try:        
            _, body = self._get_json(self._search_url, params)
        except OffUnavailable:
            if row is not None:
                return [FoodOut.model_validate(x) for x in row.payload["risultati"]]
            raise
        hits = body.get("hits") if isinstance(body, dict) else None
        results: list[FoodOut] = []
        seen: set[str] = set()
        for p in hits or []:
            if not isinstance(p, dict):
                continue
            # products without a valid barcode can't be found again later: skip them, and the doubles
            code = str(p.get("code") or "")
            if not re.fullmatch(r"\d{8,14}", code) or code in seen:
                continue
            seen.add(code)
            results.append(normalize_product(p, code))
        self._store(db, key, True, {"risultati": [f.model_dump(mode = "json") for f in results]})
        return results