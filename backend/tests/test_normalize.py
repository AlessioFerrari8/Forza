
import json
from pathlib import Path

import pytest

from app.services.off import normalize_product

FIXTURES = Path(__file__).parent / "fixtures" / "off"

def load(name: str) -> dict:
    return json.loads((FIXTURES / name).read_text())["product"]

def test_complete_product():
    food = normalize_product(load("product_3017620422003.json"))
    assert food.nome == "Nutella crema spalmabile"
    assert food.marca == "Nutella"
    assert food.per100g.kcal == 539.0
    assert food.per100g.proteine == 6.3
    assert food.per100g.fibre is None
    assert food.porzione_g == 15.0

def test_kj_only_and_sodium_only():
    food = normalize_product(load("product_8001505005707.json"))
    assert food.nome == "Pan di Stelle"
    assert food.marca == "Mulino Bianco"
    assert food.per100g.kcal == pytest.approx(482.07, abs = 0.01) # 2017 kJ / 4.184
    assert food.per100g.sale == pytest.approx(0.5) # sodium * 2,5
    assert food.per100g.carbo == 68.0 # number written as text
    assert food.porzione_g == 28.0 # from "3 biscuits (28g)"
    assert food.immagine.endswith("front_it.12.400.jpg")

# def test_empty_product():
#     pass

# def test_garbage_values_become_none():
#     pass

