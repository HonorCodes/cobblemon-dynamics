#!/usr/bin/env python3
"""Checks that every spec row of a phase is cited by the milestone plan files of that phase.

Phase 1 (the default): every row outside the TLK, MAG, FAN, TLW, QWK and ART areas and outside PHASE_2_ROWS, cited anywhere in a
Phase 1 milestone file. PHASE_2_ROWS holds the Quick Work keys of the server config, the INFO lines at load and the shared
containers of the logistics roles.
Phase 2: every row of those six areas and of PHASE_2_ROWS, except the later rows of PHASE_3_ROWS, V12_ROWS, V121_ROWS, V122_ROWS,
V20_ROWS and V21_ROWS, and each Phase 1 row with a Phase 2 part (the split-row table of the Phase 2 plan index), cited inside a task
section of a Phase 2 milestone file or of the Phase 2 plan index. A task section runs from a "## Task" or "### Task" heading to
the next heading of level 1 to 3.
Phase 3: every row of the LND area, which Phase 1 leaves out, the rows of PHASE_3_ROWS, which Phases 1 and 2 leave out, and
each earlier row with a Phase 3 part (the split-row table of the Phase 3 plan), cited inside a task section of the Phase 3 plan.
1.1: every row of the CUL, HRV and CRP areas, which Phase 1 leaves out, the rows of V11_ROWS, which Phase 1 leaves out too, and
each earlier row with a 1.1 part (the split-row table of the 1.1 plan), cited inside a task section of the 1.1 plan.
1.2: every row of the OPT, FIX, LUM, XPC, SOU, FRZ, HTR, FUEL, AIR, KIN, FRM and MCH areas, which Phase 1 leaves out, the rows
of V12_ROWS, which Phase 1 leaves out too, and each earlier row with a 1.2 part (the split-row table of the 1.2 plan), cited
inside a task section of the 1.2 plan. Every other mode leaves out the rows of V121_ROWS, V121_AREAS, V122_ROWS, V20_AREAS,
V20_ROWS, V21_AREAS and V21_ROWS.
1.2.1: the rows of V121_ROWS, new rows in earlier areas, the rows of the PCK area (V121_AREAS), and each earlier row with a
1.2.1 part (the split-row table of the 1.2.1 plan), cited inside a task section of the 1.2.1 plan.
1.2.2: the new rows of the 1.2.2 plans, which every other mode leaves out, and each earlier row that they amend or that has a
1.2.2 part (CD-REL-04 and CD-REL-05), cited inside a task section of a 1.2.2 plan.
2.0: every row of the TEAM, NAV, PRG, SNT and SHF areas (V20_AREAS), the rows of V20_ROWS (CD-REL-20), and each earlier row with
a 2.0 part (V20_PARTS, the split-row table of the 2.0 plan), except the 2.1 rows of V21_ROWS, cited inside a task section of
the 2.0 plan.
2.1: every row of the ARC area (V21_AREAS), the rows of V21_ROWS (the new rows of 2.1 in earlier areas and CD-REL-21), and
each earlier row with a 2.1 part (V21_PARTS), cited inside a task section of the 2.1 plan.
Usage: py scripts/check_plan_coverage.py [--phase {1,2,3,1.1,1.2,1.2.1,1.2.2,2.0,2.1}]
Exit code 0 when every row is cited, 1 otherwise.
"""
import argparse
import itertools
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
SPEC = ROOT / "docs/plans/2026-11-09-v1-spec-sheet.md"
PLANS = {
    "1": ("2026-11-09-phase-1-m*.md",),
    "2": (
        "2026-11-10-phase-2-m*.md",
        "2026-11-10-phase-2-plan.md",
        "2026-11-11-phase-2-quick-work.md",
        "2026-11-11-phase-2-quick-work-claims.md",
    ),
}
PHASE_2_AREAS = {"TLK", "MAG", "FAN", "TLW", "QWK", "ART"}
# Rows outside the Phase 2 areas that are Phase 2 work as a whole: the Quick Work keys of the server config (R63), the INFO
# lines at load (R65), and the shared containers of the logistics roles (R66).
PHASE_2_ROWS = (
    "CD-CFG-16", "CD-CFG-17", "CD-CFG-18", "CD-CMP-08", "CD-CMP-10", "CD-CMP-09",
    "CD-CLM-10", "CD-CLM-11", "CD-LSH-28", "CD-LSH-29", "CD-CFG-19",
)
# Phase 1 rows whose last part is Phase 2 work: the split-row table of docs/plans/2026-11-10-phase-2-plan.md.
PHASE_2_PARTS = (
    "CD-LSH-16", "CD-LSH-17", "CD-LSH-18", "CD-LSH-19", "CD-LSH-20", "CD-SEC-11",
    "CD-BAL-05", "CD-SEC-10", "CD-BAL-04", "CD-REL-14", "CD-CFG-01",
)
# Phase 3: the land claims of pastures and MineColonies (R67), and the public release.
PLANS["3"] = ("2026-11-11-phase-3-release.md",)
PHASE_3_AREAS = {"LND"}
# Rows outside the LND area that are Phase 3 work as a whole: the Quick Work flag of the Muse (R70), and the Muse's Quanta with
# Apothic Enchanting (R71).
PHASE_3_ROWS = ("CD-QWK-36", "CD-MUS-07")
# Earlier rows whose last part is Phase 3 work: the split-row table of docs/plans/2026-11-11-phase-3-release.md.
PHASE_3_PARTS = (
    "CD-REL-04", "CD-REL-05", "CD-REL-08", "CD-REL-09", "CD-REL-11", "CD-REL-12", "CD-REL-14", "CD-REL-15",
    "CD-QWK-26", "CD-QWK-27", "CD-QWK-28", "CD-QWK-29", "CD-QWK-30", "CD-QWK-31", "CD-QWK-32", "CD-QWK-33",
    "CD-CMP-08", "CD-CMP-09", "CD-CMP-10", "CD-STK-07",
    "CD-PLAT-06", "CD-UI-03", "CD-UI-09", "CD-CMP-01", "CD-CMP-03", "CD-CMP-04", "CD-CMP-05", "CD-REL-01",
    "CD-QWK-05", "CD-QWK-09", "CD-QWK-19", "CD-CFG-07", "CD-MUS-02", "CD-MUS-03", "CD-MUS-06",
)
# 1.1: the farming roles (R72) and the crops of other mods (R73), and the release 1.1.0.
PLANS["1.1"] = ("2026-11-12-v1.1-farming.md",)
V11_AREAS = {"CUL", "HRV", "CRP"}
# Rows outside the 1.1 areas that are 1.1 work as a whole: the balance checks of the two farming roles and the gate of 1.1.0.
V11_ROWS = ("CD-BAL-08", "CD-BAL-09", "CD-REL-16")
# Earlier rows whose last part is 1.1 work: the split-row table of docs/plans/2026-11-12-v1.1-farming.md.
V11_PARTS = (
    "CD-REL-04", "CD-REL-05", "CD-REL-08", "CD-REL-09", "CD-CMP-10", "CD-FX-09",
    "CD-LSH-08", "CD-ASG-12", "CD-ASG-19", "CD-LND-12", "CD-LND-16",
)
# 1.2: the new roles and the Experience Collector (R76, R79), the machines and crops of other mods with no setup (R77, R78,
# R80), the fixes of today's behaviour (R80), and the release 1.2.0.
PLANS["1.2"] = ("2026-11-15-v1.2-new-roles-and-compat.md",)
V12_AREAS = {"OPT", "FIX", "LUM", "XPC", "SOU", "FRZ", "HTR", "FUEL", "AIR", "KIN", "FRM", "MCH"}
# Rows outside the 1.2 areas that are 1.2 work as a whole: the balance checks of the new roles and targets, the capacity key of
# the Experience Collector, the creative break of the Charge Cell (R86), the gate of 1.2.0, and the arrival of a Tailwind worker on
# its sails (R91), which the Phase 2 mode leaves out.
V12_ROWS = (
    "CD-BAL-10", "CD-BAL-11", "CD-BAL-12", "CD-BAL-13", "CD-BAL-14", "CD-BAL-15", "CD-BAL-16", "CD-BAL-17",
    "CD-CFG-20", "CD-GEN-13", "CD-REL-17", "CD-TLW-11",
)
# Earlier rows whose last part is 1.2 work: the split-row table of docs/plans/2026-11-15-v1.2-new-roles-and-compat.md.
V12_PARTS = (
    "CD-REL-04", "CD-REL-05", "CD-REL-08", "CD-REL-09", "CD-CMP-08", "CD-CMP-10", "CD-UI-16", "CD-GEN-11",
    "CD-ART-01", "CD-ART-04", "CD-ART-10", "CD-ART-12", "CD-CRP-01", "CD-CRP-02", "CD-CRP-03", "CD-CRP-05", "CD-CRP-19",
    "CD-CRY-01", "CD-CRY-03", "CD-CRY-05", "CD-STK-01", "CD-BRN-03", "CD-MUS-01", "CD-PMP-01", "CD-TLK-01", "CD-MAG-01",
    "CD-CRK-01", "CD-CFG-01", "CD-CFG-07", "CD-QWK-03", "CD-FX-09", "CD-LND-12", "CD-LSH-08", "CD-ASG-12", "CD-ASG-19",
)
# 1.2.1: the full replant, the farming area and the dual-type workers (R94), and the release 1.2.1.
PLANS["1.2.1"] = ("2026-11-18-v1.2.1-replant-area-dual-type.md",)
# The new rows of 1.2.1. They lie in the areas of earlier phases, so every other mode leaves them out.
V121_ROWS = (
    "CD-LUM-31", "CD-LUM-32", "CD-LUM-33", "CD-HRV-22", "CD-HRV-23", "CD-HRV-24", "CD-CUL-11", "CD-CUL-12", "CD-CUL-13",
    "CD-CRP-23", "CD-CRP-24", "CD-CRP-25", "CD-ASG-21", "CD-ASG-22", "CD-ASG-23", "CD-ASG-24", "CD-ASG-25",
    "CD-ASG-26", "CD-LSH-30", "CD-LSH-31", "CD-LSH-32", "CD-LSH-33", "CD-LSH-34", "CD-REL-18",
)
# The Picker of R95, a new area of 1.2.1, which every other mode leaves out.
V121_AREAS = {"PCK"}
# Earlier rows whose last part is 1.2.1 work: the split-row table of docs/plans/2026-11-18-v1.2.1-replant-area-dual-type.md.
V121_PARTS = (
    "CD-LUM-17", "CD-LUM-18", "CD-HRV-08", "CD-CRP-20", "CD-BAL-08", "CD-BAL-09", "CD-ASG-16", "CD-LSH-16", "CD-CRP-22",
    "CD-QWK-03", "CD-REL-04", "CD-REL-05", "CD-BRF-03", "CD-BRF-04",
)
# 1.2.2, under the approver's delegation (R81): two plans, docs/plans/2026-11-22-v1.2.2-*.md. The new rows lie in earlier
# areas, so every other mode leaves them out, and the amended rows keep their own phase too.
PLANS["1.2.2"] = ("2026-11-22-v1.2.2-*.md",)
# The coordinator's hardening pass and the gate of 1.2.2 (R96): docs/plans/2026-11-22-v1.2.2-hardening.md.
V122_HARDENING_ROWS = ("CD-ASG-27", "CD-REL-19")
# Earlier rows with a 1.2.2 part: the v1.2.2 tag and the version of its jar (Task 2 of the hardening plan).
V122_HARDENING_PARTS = ("CD-REL-04", "CD-REL-05")
# The audit fixes: docs/plans/2026-11-22-v1.2.2-audit-fixes.md.
V122_AUDIT_ROWS = ("CD-LSH-35", "CD-LSH-36", "CD-LSH-37", "CD-ASG-28")
V122_AUDIT_PARTS = ("CD-LSH-31", "CD-LSH-30", "CD-CUL-13", "CD-CRP-24", "CD-ASG-25", "CD-LUM-29")
# The lists of 1.2.2, from both plans.
V122_ROWS = V122_HARDENING_ROWS + V122_AUDIT_ROWS
V122_PARTS = V122_HARDENING_PARTS + V122_AUDIT_PARTS
# 2.0 (R97): shared pastures and Access Lock, terrain spots and zone tether, variant/mastery/mate progression and XP/Friendship,
# Dark Sentry and Campfire Pot, Pasture Shelf and Jade, and the 2.0.0 gate.
PLANS["2.0"] = ("2026-11-28-v2.0-plan.md",)
V20_AREAS = {"TEAM", "NAV", "PRG", "SNT", "SHF"}
V20_ROWS = ("CD-REL-20",)
V20_PARTS = (
    "CD-WMD-02", "CD-WMD-03", "CD-UI-03", "CD-UI-09", "CD-SEC-01", "CD-SEC-07", "CD-SEC-10",
    "CD-LSH-01", "CD-LSH-05", "CD-LSH-10",
    "CD-LND-01", "CD-LND-02", "CD-LND-03", "CD-LND-04", "CD-LND-05", "CD-LND-12", "CD-LND-16",
    "CD-ASG-01", "CD-ASG-04", "CD-HEAL-01", "CD-HEAL-13",
    "CD-ASG-08", "CD-ASG-09", "CD-ASG-10", "CD-ASG-11", "CD-ASG-13", "CD-ASG-14", "CD-ASG-17", "CD-ASG-18",
    "CD-AI-02", "CD-AI-03", "CD-AI-04", "CD-CRP-10", "CD-CFG-12",
    "CD-STA-01", "CD-STA-06", "CD-FX-01", "CD-FX-02", "CD-FX-09",
    "CD-GEN-02", "CD-STK-02", "CD-CUL-11", "CD-HRV-24", "CD-PCK-08", "CD-FRZ-04", "CD-LUM-11",
    "CD-SOU-06", "CD-TLK-03", "CD-MAG-03", "CD-CRY-02", "CD-HTR-04", "CD-MUS-03", "CD-MUS-07", "CD-CFG-01",
    "CD-STK-01", "CD-STK-05", "CD-CMP-10", "CD-REL-08",
    "CD-UI-01", "CD-UI-02", "CD-UI-06", "CD-UI-07", "CD-UI-10", "CD-UI-12", "CD-CFG-02", "CD-CFG-14", "CD-CMP-09",
    "CD-OPT-05", "CD-OPT-07", "CD-OPT-11", "CD-OPT-13", "CD-OPT-14", "CD-OPT-16", "CD-OPT-17",
    "CD-REL-04", "CD-REL-05",
)
# 2.1 (R98, R99): the Archaeological Site and the Archaeologist, the Generator knee curve, the Friendship multiplier, the Stoker
# speed by level, and the 2.1.0 gate.
PLANS["2.1"] = ("2026-11-28-v2.1-plan.md",)
V21_AREAS = {"ARC"}
# The new rows of 2.1 in earlier areas, which every other mode leaves out, and the gate of 2.1.0.
V21_ROWS = ("CD-BAL-18", "CD-BAL-19", "CD-PRG-17", "CD-STK-08", "CD-REL-21")
# Earlier rows with a 2.1 part: the rows whose text says what changes since 2.1.
V21_PARTS = (
    "CD-GEN-02", "CD-GEN-03", "CD-BAL-01", "CD-BAL-02", "CD-PRG-08", "CD-PRG-09", "CD-PRG-10", "CD-SNT-07",
    "CD-CFG-03", "CD-STK-02", "CD-PRG-02", "CD-PRG-04",
)
ROW = re.compile(r"^\| (CD-([A-Z]+)-\d{2}) \|", re.MULTILINE)
CITE = re.compile(r"CD-[A-Z]+-\d{2}")
HEADING = re.compile(r"^#{1,3} ", re.MULTILINE)


def is_phase_2(row: str, area: str) -> bool:
    return area in PHASE_2_AREAS or row in PHASE_2_ROWS


def is_later(row: str, area: str) -> bool:
    """Work that Phase 1 leaves out: Phase 3 work and the work of 1.1, 1.2, 1.2.1, 1.2.2, 2.0 and 2.1."""
    return (
        area in PHASE_3_AREAS or row in PHASE_3_ROWS or area in V11_AREAS or row in V11_ROWS
        or area in V12_AREAS or row in V12_ROWS or row in V121_ROWS or area in V121_AREAS or row in V122_ROWS
        or area in V20_AREAS or row in V20_ROWS or area in V21_AREAS or row in V21_ROWS
    )


def require_rows(names: tuple[str, ...], rows: list[tuple[str, str]], lists: str) -> None:
    unknown = sorted(set(names) - {row for row, _ in rows})
    if unknown:
        raise SystemExit(f"{lists} names rows that the spec sheet lacks: {', '.join(unknown)}")


def spec_rows(phase: str) -> list[str]:
    rows = [(m.group(1), m.group(2)) for m in ROW.finditer(SPEC.read_text(encoding="utf-8"))]
    if phase == "1":
        return [row for row, area in rows if not is_phase_2(row, area) and not is_later(row, area)]
    if phase == "3":
        require_rows(PHASE_3_PARTS + PHASE_3_ROWS, rows, "PHASE_3_PARTS or PHASE_3_ROWS")
        return [row for row, area in rows if area in PHASE_3_AREAS] + list(PHASE_3_ROWS) + list(PHASE_3_PARTS)
    if phase == "1.1":
        require_rows(V11_PARTS + V11_ROWS, rows, "V11_PARTS or V11_ROWS")
        later = V121_ROWS + V21_ROWS
        return [row for row, area in rows if area in V11_AREAS and row not in later] + list(V11_ROWS) + list(V11_PARTS)
    if phase == "1.2":
        require_rows(V12_PARTS + V12_ROWS, rows, "V12_PARTS or V12_ROWS")
        later = V121_ROWS + V21_ROWS
        return [row for row, area in rows if area in V12_AREAS and row not in later] + list(V12_ROWS) + list(V12_PARTS)
    if phase == "1.2.1":
        require_rows(V121_PARTS + V121_ROWS, rows, "V121_PARTS or V121_ROWS")
        return [row for row, area in rows if area in V121_AREAS] + list(V121_ROWS) + list(V121_PARTS)
    if phase == "1.2.2":
        require_rows(V122_PARTS + V122_ROWS, rows, "V122_PARTS or V122_ROWS")
        return list(V122_ROWS) + list(V122_PARTS)
    if phase == "2.0":
        require_rows(V20_PARTS + V20_ROWS, rows, "V20_PARTS or V20_ROWS")
        return [row for row, area in rows if area in V20_AREAS and row not in V21_ROWS] + list(V20_ROWS) + list(V20_PARTS)
    if phase == "2.1":
        require_rows(V21_PARTS + V21_ROWS, rows, "V21_PARTS or V21_ROWS")
        return [row for row, area in rows if area in V21_AREAS] + list(V21_ROWS) + list(V21_PARTS)
    require_rows(PHASE_2_PARTS + PHASE_2_ROWS, rows, "PHASE_2_PARTS or PHASE_2_ROWS")
    later = PHASE_3_ROWS + V12_ROWS + V121_ROWS + V122_ROWS + V20_ROWS + V21_ROWS
    return [row for row, area in rows if is_phase_2(row, area) and row not in later] + list(PHASE_2_PARTS)


def task_sections(text: str) -> str:
    """The text of every task section: from a '## Task' or '### Task' heading to the next heading of level 1 to 3."""
    starts = [m.start() for m in HEADING.finditer(text)] + [len(text)]
    return "\n".join(text[start:end] for start, end in itertools.pairwise(starts)
                     if text.startswith(("## Task ", "### Task "), start))


def cited(plan: pathlib.Path, phase: str) -> set[str]:
    text = plan.read_text(encoding="utf-8")
    return set(CITE.findall(text if phase == "1" else task_sections(text)))


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--phase", choices=list(PLANS), default="1", help="the phase or version to check (default 1)")
    phase = parser.parse_args().phase
    rows = spec_rows(phase)
    plans = sorted({plan for pattern in PLANS[phase] for plan in (ROOT / "docs/plans").glob(pattern)})
    found = set()
    for plan in plans:
        found |= cited(plan, phase)
    missing = [row for row in rows if row not in found]
    print(f"phase {phase} rows: {len(rows)}, plan files: {len(plans)}, cited: {len(set(rows) & found)}")
    for row in missing:
        print(f"  missing: {row}")
    print(f"missing: {len(missing)}")
    return 1 if missing else 0


if __name__ == "__main__":
    sys.exit(main())
