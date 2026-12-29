

from typing import Annotated

from fastapi import APIRouter, Depends, HTTPException, Path, Query, Request, status

from app.db import DB
from app.ratelimit import lookup_rate_limit
from app.schemas.foods import FoodOut, FoodSearchOut
from app.services.off import OffUnavailable

# every call can reach OFF: the limit protects both OFF and the server
router = APIRouter(prefix = "/foods", tags = ["foods"], dependencies = [Depends(lookup_rate_limit)])

_ERRORS = { 429: { "description": "Too many requests" },
            502: { "description": "Open Food Facts not reachable: the app offers to create the food"}}


def _off_down() -> HTTPException:
    return HTTPException(status.HTTP_502_BAD_GATEWAY, detail = "Open Food Facts non disponibile")

@router.get("/barcode/{ean}", response_model = FoodOut,
            responses = { 404: { "description": "Product not found"}, **_ERRORS})
def barcode(ean: Annotated[str, Path(pattern = r"^\d{8,14}$", description = "EAN-8/13, UPC-A/E, GTIN-14")],
            request: Request, db: DB) -> FoodOut:
    try:
        food = request.app.state.off.barcode(db, ean)
    except OffUnavailable:
        raise _off_down() from None
    if food is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, detail = "Prodotto non trovato")
    return food

@router.get("/search", response_model = FoodSearchOut, responses = _ERRORS)
def search(q: Annotated[str, Query(min_length = 2, max_length = 100)], request: Request, db: DB,
           page: Annotated[int, Query(ge = 1, le = 50)] = 1) -> FoodSearchOut:
    # "    Nutella   " and "nutella" are the same search, and the same cache row
    query = " ".join(q.lower().split())
    if len(query) < 2:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, detail = "Ricerca troppo corta")
    try:
        results = request.app.state.off.search(db, query, page)
    except OffUnavailable:
        raise _off_down() from None
    return FoodSearchOut(query = query, page = page, risultati = results)
