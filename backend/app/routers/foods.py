

from typing import Annotated

from fastapi import APIRouter, HTTPException, Path, Request, status

from backend.app.db import DB
from app.schemas.foods import FoodOut
from app.services.off import OffUnavailable

router = APIRouter(prefix = "/foods", tags = ["foods"])

_ERRORS = { 502: { "description": "Open Food Facts not reachable: the app offers to create the food"}}


def _off_down() -> HTTPException:
    return HTTPException(status.HTTP_502_BAD_GATEWAY, detail = "Open Food Facts non disponibile")

@router.get("/barcode/{ean}", response_model = FoodOut, responses = { 404: { "description", "Product not found"}, **_ERRORS})
def barcode(ean: Annotated[str, Path(pattern = r"^\d{8,14}$", description = "EAN-8/13, UPC-A/E, GTIN-14")],
            request: Request, db: DB) -> FoodOut:
    try:
        food = request.app.state.off.barcode(db, ean)
    except OffUnavailable:
        raise _off_down() from None
    if food is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, detail = "Prodotto non trovato")