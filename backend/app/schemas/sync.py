"""
The records of the app, one class per table. Same names as the Room entities (their @SerialName)

The server doesn't use most of these values: it checks them, so a bug in one phone can't fill the
account with data that breaks the others
"""

import re
from datetime import date
from typing import Annotated, Any, Literal
from uuid import UUID

from pydantic import BaseModel, ConfigDict, Field, field_validator, model_validator

from app.schemas.foods import Per100g

MAX_MS = 4_102_444_800_000 # year 2100

Ms = Annotated[int, Field(ge = 0, le = MAX_MS)]
Name = Annotated[str, Field(min_length = 1, max_length = 120)]
Note = Annotated[str, Field(max_length = 2000)]
Ean = Annotated[str, Field(pattern = r"^\d{8,14}$")]
# id in the exercise catalog ("barbell-bench-press") or UUID of a custom exercise
ExerciseRef = Annotated[str, Field(pattern = r"^[a-z0-9][a-z0-9_-]{0,63}$")]
Quantity = Annotated[float, Field(gt = 0, le = 5000)]

Muscle = Literal["petto", "dorso", "lombari", "trapezi", "spalle", "bicipiti", "tricipiti", "avambracci",
                 "addominali", "obliqui", "glutei", "quadricipiti", "femorali", "adduttori", "abduttori",
                 "polpacci", "collo", "cardio"]
Equipment = Literal["bilanciere", "bilanciere_ez", "trap_bar", "manubri", "kettlebell", "macchina", "smith",
                    "cavi", "corpo_libero", "sbarra", "parallele", "elastici", "palla_medica",
                    "cardio_macchina", "altro"]
BodyPart = Literal["collo", "spalle", "petto", "vita", "fianchi", "braccio_sx", "braccio_dx",
                   "avambraccio_sx", "avambraccio_dx", "coscia_sx", "coscia_dx", "polpaccio_sx",
                   "polpaccio_dx", "massa_grassa_pct"]

_UUID = re.compile(r"[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")
_EAN = re.compile(r"\d{8,14}")

class Record(BaseModel):
    model_config = ConfigDict(extra = "forbid", allow_inf_nan = False)

    id: UUID
    # when the phone changed it: between two versions the newest wins
    updated_at: Ms
    # a deleted record stays as a tombstone, or the otehr phones would never know
    deleted_at: Ms | None = None

class ExerciseCustom(Record):
    nome: Name
    nome_en: Name | None = None
    gruppo_primario: Muscle
    gruppi_secondari: list[Muscle] = Field(default_factory = list, max_length = 10)
    attrezzo: Equipment
    tipo: Literal["carico_reps", "corpo_libero", "tempo"]
    note: Note | None = None

class Routine(Record):
    nome: Name
    note: Note | None = None
    posizione: int = Field(0, ge = 0, le = 100_000)

class RoutineExercise(Record):
    routine_id: UUID
    exercise_id: ExerciseRef
    posizione: int = Field(ge = 0, le = 100_000)
    serie_target: int = Field(3, ge = 1, le = 20)
    reps_min: int | None = Field(None, ge = 1, le = 100)
    reps_max: int | None = Field(None, ge = 1, le = 100)
    durata_target_s: int | None = Field(None, ge = 1, le = 86_400)
    recupero_s: int | None = Field(None, ge = 0, le = 3600)
    note: Note | None = None

class Workout(Record):
    routine_id: UUID | None = None
    nome: Name
    inizio_ms: Ms
    fine_ms: Ms | None = Field(None, description = "null = still going")
    note: Note | None = None

class WorkoutSet(Record):
    workout_id: UUID
    exercise_id: ExerciseRef
    set_index: int = Field(ge = 0, le = 100_000)
    tipo: Literal["normale", "riscaldamento", "drop", "cedimento"] = "normale"
    peso_kg: float | None = Field(None, ge = 0, le = 1000)
    reps: int | None = Field(None, ge = 0, le = 1000)
    rpe: float | None = Field(None, ge = 1, le = 10)
    durata_s: int | None = Field(None, ge = 0, le = 86_400)
    completato: bool = True
    note: Note | None = None

class FoodCustom(Record):
    nome: Name
    marca: Name | None = None
    ean: Ean | None = None
    per100g: Per100g
    porzione_g: Quantity | None = None

class _WithFood(Record):
    # a food with its valeus copied inside: it doesn't change if the food does

    fonte: Literal["off", "custom", "ricetta", "veloce"]
    food_ref: str
    nome: Name
    marca: Name | None = None
    per100g: Per100g
    quantita_g: Quantity

    @model_validator(mode = "after")
    def _check_ref(self):
        # OFF uses the barcode, everything else UUID of a record
        pattern = _EAN if self.fonte == "off" else _UUID
        if not pattern.fullmatch(self.food_ref):
            raise ValueError("food_ref does not match fonte")
        return self

class FoodLog(_WithFood):
    data: date
    pasto: Literal["colazione", "pranzo", "cena", "snack"]

class Recipe(Record):
    nome: Name
    porzioni: int = Field(1, ge = 1, le = 100)
    peso_cotto_g: float | None = Field(None, gt = 0, le = 100_000)
    note: Note | None = None

class RecipeIngredient(_WithFood):
    fonte: Literal["off", "custom"]
    recipe_id: UUID
    posizione: int = Field(ge = 0, le = 100_000)

class WaterLog(Record):
    data: date
    ml: int = Field(ge = 1, le = 10_000)

class WeightLog(Record):
    data: date
    peso_kg: float = Field(ge = 20, le = 500)
    note: Note | None = None

class Measurement(Record):
    data: date
    tipo: BodyPart
    valore: float = Field(ge = 0, le = 300)

class StepsDay(Record):
    data: date
    origine: Literal["manuale", "health_connect"]
    passi: int = Field(ge = 0, le = 200_000)

class Profile(Record):
    # Goals and preferences. One per user: its id is the user id

    sesso: Literal["m", "f"] | None = None
    anno_nascita: int | None = Field(None, ge = 1900, le = 2100)
    altezza_cm: float | None = Field(None, ge = 50, le = 272)
    livello_attivita: Literal["sedentario", "leggero", "moderato", "attivo", "molto_attivo"] | None = None
    obiettivo: Literal["massa", "definizione", "mantenimento"] | None = None
    peso_obiettivo_kg: float | None = Field(None, ge = 20, le = 500)
    kcal_obiettivo: int | None = Field(None, ge = 500, le = 10_000)
    proteine_g: int | None = Field(None, ge = 0, le = 1000)
    carbo_g: int | None = Field(None, ge = 0, le = 2000)
    grassi_g: int | None = Field(None, ge = 0, le = 1000)
    acqua_ml_obiettivo: int | None = Field(None, ge = 0, le = 10_000)
    passi_obiettivo: int | None = Field(None, ge = 0, le = 100_000)
    unita_peso: Literal["kg", "lb"] = "kg"
    tema: Literal["scuro", "chiaro", "sistema"] = "scuro"
    lingua: Literal["it", "en"] = "it"

# table name in the sync messages, its schema
TABLES: dict[str, type[Record]] = {
    "profile": Profile,
    "exercise_custom": ExerciseCustom,
    "routine": Routine,
    "routine_exercise": RoutineExercise,
    "workout": Workout,
    "workout_set": WorkoutSet,
    "food_custom": FoodCustom,
    "food_log": FoodLog,
    "recipe": Recipe,
    "recipe_ingredient": RecipeIngredient,
    "water_log": WaterLog,
    "weight_log": WeightLog,
    "measurement": Measurement,
    "steps_day": StepsDay,
}

class SyncRequest(BaseModel):
    model_config = ConfigDict(extra = "forbid")

    # number of the last change this phone knows; 0 = send me everything
    cursor: int = Field(0, ge = 0)
    # raw records: each one is checked on its own, so a bad one doesn't stop the others
    changes: dict[str, list[dict[str, Any]]] = Field(default_factory = dict)

    @field_validator("changes")
    @classmethod
    def _known_tables(cls, v: dict) -> dict:
        if unknown := v.keys() - TABLES.keys():
            raise ValueError(f"unknown tables: {sorted(unknown)}")
        return v

class Conflict(BaseModel):
    table: str
    id: str
    reason: Literal["stale", "clock_skew", "invalid"] = Field(
        description = "stale: the server has a newer version, in server_record; "
            "clock_skew: the clock of the phone is ahead, send it again with server_time; "
            "invalid: the record can't be accepted")
    server_record: dict[str, Any] | None = None

class SyncResponse(BaseModel):
    cursor: int = Field(description = "To send in the next request. Lower than the one received = "
                        "the server lost data (old backup): the phone must send everything again")
    has_more: bool = Field(description = "true = there are more changes, ask again with the new cursor")
    server_time: int = Field(description = "UTC ms")
    changes: dict[str, list[dict[str, Any]]]
    conflicts: list[Conflict]
