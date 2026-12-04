# IS 1476 Group Project - Team 2 (Section 173)

Quality engagement on the **Al-Manara Student Registration System**: quality requirements, test design,
automated tests, defect reports, a usability evaluation, and a quality report.

**Verdict:** the supplied build is not ready for an add period. The suite runs 114 tests; 72 pass and 42 fail,
and every failure traces to one of 10 defects (2 critical, 5 major, 1 moderate, 2 minor).

## Team

| Member | Student ID | Role | Component |
|---|---|---|---|
| Abdulrahman Mohammed Mothana | 444010462 | Test lead | D1, D2 |
| Abdullrhman Hassan Almujadeb | 444010449 | Automation | D3, D4 |
| Abdullah Ali Alrshoud | 445011701 | Defect management | D5 |
| Abdullah Mohammed Alsadoun | 445011585 | Usability | D6 |
| Faris Khalid Alsaif | 446003583 | Reporting | D7 |
| All members | | | D8, D9 |

## Deliverables

| File | Deliverable |
|---|---|
| `Repository_Copy_GitHub.zip` | Copy of the team repository (github.com/abmothana/IS1476-Project-173-G02), as the client asked in ruling 11 |
| `evidence/` | Screenshots that prove each defect in D5, one folder per defect |
| `IS1476_Team2_D1_Quality_Requirements.docx` | D1 - four prioritised ISO/IEC 25010:2023 characteristics, measurable requirements QR1-QR4, quality-in-use targets |
| `IS1476_Team2_D2_Ambiguity_Log.docx` | D2 - our five questions, the client's rulings to all teams, and the assumptions we tested |
| `IS1476_Team2_D3_Test_Plan_and_Cases.docx` | D3 - test plan, 39 test conditions, 114 test cases with results |
| `D4/` | D4 - the unchanged application and the JUnit 5 test suite |
| `IS1476_Team2_D5_Defect_Log.docx` | D5 - ten defect reports; screenshots in `evidence/DEF-xx/` |
| `IS1476_Team2_D6_Usability_Evaluation.docx` | D6 - heuristic evaluation and a moderated test with five participants |
| `IS1476_Team2_D7_Quality_Report.docx` | D7 - results, metrics, traceability matrix, AI comparison, AI declaration |
| `IS1476_Team2_D8_Work_Allocation.docx` | D8 - work-allocation record |
| `IS1476_Team2_D9_Presentation.pptx` | D9 - presentation slides |
| `docs/client-email.txt` | Our questions to the client and the answers (source for D2) |
| `docs/client-note-all-teams.txt` | The client's rulings sent to all teams (source for D2) |
| `Project Report Template G02-173.docx` | Cover page |

## Run the tests (one command)

Needs JDK 17 or later. No internet connection is needed; the JUnit jar is included.

Windows:

    cd D4
    run-tests.bat

Linux / macOS:

    cd D4
    sh run-tests.sh

Expected result on the supplied build: **114 tests, 72 passed, 42 failed** (the failures are the defects in D5).
The AI-generated suite used for the comparison in D7 runs separately with `run-ai-suite.bat` / `run-ai-suite.sh`.
See `D4/README.md` for what each test file covers.

## Defects found

| ID | Defect | Severity |
|---|---|---|
| DEF-01 | A refused add still takes a seat, which is never given back | Critical |
| DEF-02 | Only the first prerequisite of a course is checked | Major |
| DEF-03 | Back-to-back sessions that only touch are refused as a clash | Major |
| DEF-04 | Drop is refused for the whole of a term that crosses 31 December | Major |
| DEF-05 | A total exactly at the credit limit (18, 12, 21) is refused | Major |
| DEF-06 | A course passed with C+ can be taken again | Moderate |
| DEF-07 | Every refusal shows only "Registration failed." | Major |
| DEF-08 | When several rules fail, the wrong rule is reported | Minor |
| DEF-09 | `findCourse` is documented as case-insensitive but is not (found by code review) | Minor |
| DEF-10 | Every registration is lost when the system restarts | Critical |
