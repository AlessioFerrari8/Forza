"""What the API sends back for a food. The Android app reads the same names."""

from __future__ import annotations

from pydantic import BaseModel, ConfigDict, Field


class Per100g(BaseModel):
    """Nutrition values per 100 g (or 100 ml). None = not known."""

    model_config = ConfigDict(extra="forbid", allow_inf_nan=False)

    kcal: float | None = Field(None, ge=0, le=1000)
    proteine: float | None = Field(None, ge=0, le=100)
    carbo: float | None = Field(None, ge=0, le=100)
    zuccheri: float | None = Field(None, ge=0, le=100)
    grassi: float | None = Field(None, ge=0, le=100)
    saturi: float | None = Field(None, ge=0, le=100)
    fibre: float | None = Field(None, ge=0, le=100)
    sale: float | None = Field(None, ge=0, le=100)


class FoodOut(BaseModel):
    ean: str = Field(pattern=r"^\d{8,14}$")
    nome: str
    marca: str | None = None
    per100g: Per100g
    porzione_g: float | None = Field(None, gt=0, description="Grams in one serving, if known")
    immagine: str | None = Field(None, description="Image URL (Open Food Facts, ODbL)")


class FoodSearchOut(BaseModel):
    query: str
    page: int
    risultati: list[FoodOut]
