#!/usr/bin/env python3
"""Calcula valor ganado a partir de un CSV de actividades."""

import csv
import sys
from decimal import Decimal, InvalidOperation
from pathlib import Path


EXPECTED_HEADER = ["id", "bac", "pct_plan", "pct_aceptado", "ac"]


def read_activities(path):
    activities = []
    seen_ids = set()

    try:
        with path.open("r", encoding="utf-8-sig", newline="") as stream:
            reader = csv.reader(stream, strict=True)
            header = next(reader, None)
            if header != EXPECTED_HEADER:
                raise ValueError(
                    "encabezado incorrecto; se requiere "
                    + ",".join(EXPECTED_HEADER)
                )

            for row in reader:
                line_number = reader.line_num
                if not row or all(not value.strip() for value in row):
                    continue
                if len(row) != len(EXPECTED_HEADER):
                    raise ValueError(
                        f"fila {line_number}: se esperaban "
                        f"{len(EXPECTED_HEADER)} campos y se recibieron {len(row)}"
                    )

                activity_id = row[0].strip()
                if not activity_id:
                    raise ValueError(f"fila {line_number}: id vacío")
                if activity_id in seen_ids:
                    raise ValueError(
                        f"fila {line_number}: id duplicado '{activity_id}'"
                    )
                seen_ids.add(activity_id)

                try:
                    bac, planned, accepted, actual = (
                        Decimal(value.strip()) for value in row[1:]
                    )
                except InvalidOperation as error:
                    raise ValueError(
                        f"fila {line_number}: importe o porcentaje no numérico"
                    ) from error

                if not all(value.is_finite() for value in (bac, planned, accepted, actual)):
                    raise ValueError(f"fila {line_number}: no se permiten valores no finitos")
                if bac < 0 or actual < 0:
                    raise ValueError(f"fila {line_number}: BAC y AC deben ser no negativos")
                for field, percentage in (
                    ("pct_plan", planned),
                    ("pct_aceptado", accepted),
                ):
                    if percentage < 0 or percentage > 100:
                        raise ValueError(
                            f"fila {line_number}: {field} debe estar entre 0 y 100"
                        )

                activities.append((bac, planned, accepted, actual))
    except UnicodeDecodeError as error:
        raise ValueError("el archivo debe estar codificado en UTF-8") from error
    except csv.Error as error:
        raise ValueError(f"CSV mal formado: {error}") from error

    if not activities:
        raise ValueError("el CSV no contiene actividades")
    return activities


def format_amount(value):
    return f"{value:.2f}"


def format_ratio(numerator, denominator):
    return "No aplica" if denominator == 0 else format_amount(numerator / denominator)


def main(argv):
    if len(argv) != 2:
        print(f"Uso: {Path(argv[0]).name} <archivo.csv>", file=sys.stderr)
        return 2

    path = Path(argv[1])
    try:
        activities = read_activities(path)
    except (OSError, ValueError) as error:
        print(f"Error: {error}", file=sys.stderr)
        return 2

    bac = sum((activity[0] for activity in activities), Decimal("0"))
    pv = sum(
        (activity[0] * activity[1] / Decimal("100") for activity in activities),
        Decimal("0"),
    )
    ev = sum(
        (activity[0] * activity[2] / Decimal("100") for activity in activities),
        Decimal("0"),
    )
    ac = sum((activity[3] for activity in activities), Decimal("0"))

    print(f"BAC: {format_amount(bac)}")
    print(f"PV:  {format_amount(pv)}")
    print(f"EV:  {format_amount(ev)}")
    print(f"AC:  {format_amount(ac)}")
    print(f"SV:  {format_amount(ev - pv)}")
    print(f"CV:  {format_amount(ev - ac)}")
    print(f"SPI: {format_ratio(ev, pv)}")
    print(f"CPI: {format_ratio(ev, ac)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
