---
name: rds-document
description: >-
  Standard guidelines, principles, format, and table templates for creating and reviewing
  FPT University RDS (Requirement & Design Specification — Template 2, <RDS><DaQL>)
  Requirement Specifications (Functional Description & Business Rules) and Design
  Specifications (UI Design, Database Access, SQL Commands). Activate whenever the user
  asks to write, generate, update, or review Use Case Requirement Specifications or
  Screen/Function Design Specifications in an RDS document.
---

# FPT University RDS Guide — Requirement & Design Specifications

Follow these exact structural, formatting, and specification rules (from the FPT University `<RDS><DaQL>` / Template 2 – RDS standard) whenever authoring, generating, or reviewing **Requirement Specifications** and **Design Specifications**.

> **Language Convention**: Write all table contents, use case specifications, field descriptions, and technical specifications in **English** (matching the official `<RDS><DaQL>` examples), unless the user explicitly instructs otherwise.

---

## 4. Requirement Specifications (Per Use Case)

Follow the official FPT University RDS Word template hierarchy (`II. Requirement Specifications`):
- **`<N>. <<Feature Name>>`** (e.g., `2. Common Functions`, `3. Patron Feature`)
  - **`<N>.<M> <<UseCaseCode_UC Name>>`** (e.g., `2.1 UC-2_Login System`, `3.1 UC-5_Order a Meal`)
    - **`a. Functional Description`** (or `a. Functionalities`)
    - **`b. Business Rules`** — *"Provide the business rules that are applied only to the use case."* (Write **`None`** if no UC-exclusive business rules need to be defined locally.)

### `a. Functional Description` Template
Use this exact structured specification table:

| Field | Specification Content |  |  |
| :--- | :--- | :--- | :--- |
| **UC ID and Name:** | `UC-<X>_<Verb + Object>` (e.g., `UC-2_Login System`, `UC-5 Order a Meal`) |  |  |
| **Created By:** | `<Author Name>` | **Date Created:** | `<Date>` (e.g., `16/Jun/2023`) |
| **Primary Actor:** | `<Initiating Actor>` | **Secondary Actors:** | `<Supporting/External System Actor, or None>` |
| **Trigger:** | Business event, system event, or user action that initiates the UC and alerts the system to begin testing preconditions. |  |  |
| **Description:** | Brief summary of the reason for and outcome of the UC (high-level flow & outcome, or User Story: *"As a `<actor>`, I want to `<action>` so that `<benefit>`."*). |  |  |
| **Preconditions:** | Testable conditions that MUST be true before the UC starts. Label sequentially: **`PRE-1:`**, **`PRE-2:`**, ... |  |  |
| **Postconditions:** | Guaranteed system state after successful conclusion. Label sequentially: **`POST-1:`**, **`POST-2:`**, ... |  |  |
| **Normal Flow:** | **`<X>.0 <Flow Name>`**<br>1. Actor performs action... *(see `<X>.0.E1`, `<X>.0.E2`)*<br>2. System responds...<br>3. Actor selects/inputs data... *(see `<X>.1`)*<br>... |  |  |
| **Alternative Flows:** | **`<X>.1 <Alternative Flow 1 Name>`** (or **`None`**)<br>1. Actor chooses alternative successful path... *(see `<X>.1.E1` if an exception can occur here)*<br>2. Return to step `k` of normal flow (or UC ends). |  |  |
| **Exceptions:** | **`<X>.0.E1 <Normal-Flow Exception Condition>`**<br>1. System informs actor of error.<br>2a. If actor cancels, then system terminates use case.<br>2b. Else if actor retries / picks another option, then system restarts or returns to step `k` of normal flow.<br>**`<X>.1.E1 <Alt-Flow Exception Condition>`**<br>1. System handles error occurring inside Alternative Flow `<X>.1`... |  |  |
| **Priority:** | `High` / `Medium` / `Low` or `Must Have` / `Should Have` / `Could Have` (consistent with functional requirements). |  |  |
| **Frequency of Use:** | Concise rating ONLY: `High` / `Medium` / `Low` (or `Must Have` / `Should Have` / `Could Have`). Do NOT write lengthy quantitative prose or peak-hour descriptions. |  |  |
| **Business Rules:** | **Identifiers ONLY** (e.g., `BR-1, BR-2, BR-3` or `FR1, FR2, FR3`). **Never paste full rule text here**—keep full definitions in `b. Business Rules` or the shared Business Rules repository. |  |  |
| **Other Information:** | Quality attributes (NFRs), associated functional rules outside the dialog flow (e.g., cancellation/default-value rules), and **systemic failure handling** (timeout/network loss: state whether DB/external changes are rolled back, completed, partially completed with known state, or undetermined). |  |  |
| **Assumptions:** | Explicit assumptions regarding this use case or how it executes (e.g., expected usage ratios, operational constraints). |  |  |

#### Strict Authoring & Numbering Rules (`Functional Description Contents`)
0. **Black-Box Business Language & UI-Realism Rule (CRITICAL)**:
   - Section II (`Requirement Specifications`) MUST be written in **business / user-observable terms** (Actor ↔ System behavior), **NEVER** exposing internal implementation identifiers such as Servlet/DAO/Java class & method names (`HomeServlet`, `RoomTypeDAO.getAllActive()`), raw database column/table names (`IsActive = 1`, `PricePerNight`), JSP file paths (`/WEB-INF/...`), HTTP method/query strings (`GET /details?action=preview`), or Java exception class names (`SQLException`).
   - Avoid narrow technical UI widget jargon where plain domain wording is clearer (e.g., write *"room type cards with Previous/Next navigation controls"* rather than *"carousel container"*).
   - Always inspect both the **backend code AND the frontend UI controls** to guarantee 100% behavioral accuracy, then express those real rules in clean domain language. Reserve technical code/SQL/endpoint details for **Section III (Design Specifications)**.
   - Keep `Alternative Flows` strictly scoped to the current Use Case (do NOT include unrelated navigation links/CTAs that belong to other Use Cases).
1. **UC ID & Name**: Unique integer sequence ID (`X`), concise `Action Verb + Object` name stating user value.
2. **Trigger vs. Preconditions (Role- & State-Testable)**:
   - **Trigger** = the event/action that *starts* the UC and prompts the system to test preconditions.
   - **Preconditions** (`PRE-1:`, `PRE-2:`) = concrete, **system-testable** role/authorization and prerequisite state conditions that must hold true before execution begins (e.g., *"PRE-1: The user accesses the system as an unauthenticated Guest or an authenticated Customer (not an Administrator account)."* or *"PRE-1: The user is signed in with an active Customer account linked to a valid Customer profile."*). **Avoid vague filler** such as *"The website is available"*.
3. **Postconditions (`POST-1:`, `POST-2:`)**: Concrete persisted/observable states after *successful* completion (e.g., order stored with status `"Accepted"`, inventory updated, audit/activity logged).
4. **Normal Flow (`X.0`)**:
   - Alternating numbered dialog between **Actor actions** and **System responses** under normal, expected conditions.
   - Embed inline cross-references at the exact branching/validation step: `(see X.1)`, `(see X.0.E1, X.0.E2)`, or inline loops `(continue normal flow) or requests to modify (return to step 2)`.
5. **Alternative Flows (`X.Y`)**:
   - Represent **other successful usage scenarios** (NOT errors/failures—put failures in `Exceptions`).
   - Numbered `X.1`, `X.2`, `X.3`... where `X` = UC ID and `Y` = alternative flow sequence.
   - **Always specify**: (a) where it branches off from Normal Flow (via `(see X.Y)` in Normal Flow), and (b) where it **rejoins** Normal Flow (`Return to step k of normal flow.`) or concludes.
   - An alternative flow can trigger its own exception (`(see X.Y.EZ)`).
6. **Exceptions (`X.Y.EZ`)**:
   - Represent **anticipated error/failure conditions** and recovery paths.
   - **Exact Formula `X.Y.EZ`**:
     - `X` = Use Case ID
     - `Y` = **`0`** if the exception occurs in **Normal Flow (`X.0`)**, or **`> 0`** (`1, 2, ...`) if it occurs in **Alternative Flow (`X.Y`)**
     - `E` = literal exception marker
     - `Z` = exception sequence number within that flow (e.g., `5.0.E1`, `5.0.E2` for Normal Flow of UC-5; `5.1.E1` for Alternative Flow `5.1` of UC-5).
   - For branching recovery choices inside an exception, use sub-step lettering **`2a.` / `2b.`** (e.g., `2a. If Actor cancels, then System terminates use case.` / `2b. Else if Actor modifies input, then return to step 4 of normal flow.`), or explicit UC transitions (`=> UC stops, change to UC-1_View Home Page`).
   - **UI vs. Server Validation Consistency**: Never describe UI-impossible actions in `Exceptions` as if the user performed them on the form (e.g., if a `+/-` picker locks child count at `>= 0`, do NOT write *"the user selects a negative number of children"*; keep range invariants in `Business Rules` and phrase server-side boundary guards as *"submitted guest count request falls outside permitted bounds"*).
7. **Frequency of Use**: Use ONLY a concise rating label (`High`, `Medium`, `Low`, or `Must Have`, `Should Have`, `Could Have`) — no verbose quantitative estimates or peak-hour explanations.
8. **Business Rules**: In table `a`, list **only rule IDs**. Define UC-specific rules in table `b. Business Rules` right below.

### `b. Business Rules` Table
Provide only the **true business rules** (domain policies, eligibility constraints, validation rules, pricing/refund formulas, security/lockout policies, visibility policies) **applied to this use case**.
- **NEVER** put UI layout descriptions (what fields/buttons/cards look like) into `b. Business Rules`—UI details belong in Section III (`Design Specifications -> UI Design`).
- Prefer reusing existing project `BR-XX` IDs from the document's shared Business Rules repository whenever applicable; only define new UC-exclusive rules when a real business constraint is not already covered. If no UC-exclusive rules need to be defined locally, write **`None`**.

| ID | Business Rule | Business Rule Description |
| :--- | :--- | :--- |
| `BR1` *(or `FR1`)* | Password Encoding | User's password must be encoded/hashed (e.g., BCrypt/SHA-256/MD5 per project standard). |
| `BR2` *(or `FR2`)* | Invalid Logging In | User cannot be authenticated if:<br>• Login credentials are incorrect<br>• Account has not been verified<br>• Account has been locked or blocked |
| `BR3` *(or `FR3`)* | Account Locking | If user inputs wrong login details 6 times continuously, the account is locked for 30 minutes. |

*(Ensure the ID prefix used here—`BR` or `FR`—matches the `Business Rules:` row in `a. Functional Description` 100%.)*

9. **Other Information (Concise, 1–3 Short Bullets or `None`)**:
   - Write **`None`** if the Use Case has no notable supplementary behavior beyond the Normal/Alternative flows and Business Rules.
   - Otherwise, write **1–3 concise bullet points** covering ONLY real, implemented behaviors in the codebase (avoid speculative wording like *"may support"* or *"consider implementing"*):
     - **List / View UCs:** Pagination, default sorting, keyword search, filter options, or quick navigation actions available on that screen (e.g., Edit/Delete links from a Detail view).
     - **Create / Update UCs:** Default initial status, locked/non-editable fields under specific statuses, or immediate effect of changes.
     - **Delete / Cancel UCs:** Whether deletion/cancellation is hard-delete (irreversible) or soft-delete/status change, confirmation dialog requirement, and impact on related records.
     - **Systemic / Failure Notes (when critical, e.g., Booking/Payment):** Brief note on rollback or state consistency if a transaction fails mid-way.
   - **NEVER** copy-paste `Other Information` verbatim from another Use Case.

10. **Assumptions (Concise, 1–3 Short Bullets — Grounded & UC-Specific)**:
    - Keep to **1–3 short, concrete bullet points** specific to this Use Case (do NOT leave blank; avoid generic filler or copy-pasting from other UCs).
    - Focus on 3–4 practical angles:
      - **Data & Workflow Readiness:** Underlying master data is properly linked and valid statuses/states are predefined in the system (e.g., Room belongs to a valid Room Type; booking statuses are clearly defined).
      - **Access & Integrity Enforcement:** Role-based permissions and server-side validation/ownership checks are enforced.
      - **User Awareness (when relevant):** The actor knows how to navigate the dashboard or understands the impact of irreversible actions (e.g., deleting a room or canceling a booking).
      - **External / Shared Services (only if actually used by this UC):** E.g., email/notification or payment gateway services are configured and operational.

---

## 5. Design Specifications (Per Screen / Function)

Follow the official FPT University RDS Word template hierarchy (`III. Design Specifications`):
- **`<N>. <<Feature Name>>`**
  - **`<N>.<M> <<SubFeature Name>>`** (e.g., `1.2 System Access`)
    - **`a. <<Screen/Function Name>>`** (e.g., `a. User Login`, `b. Setting List`, `c. Setting Details`)
      - Brief description of the screen/function
      - **`Related use cases:`** bulleted list of mapped UC IDs & names (e.g., `• UC02_Login System`)
      - Followed by **3 mandatory subsections**: **`UI Design`**, **`Database Access`**, and **`SQL Commands`**.

### 5.1 `UI Design` (Mockup Prototype + Field Descriptions Table)
1. **UI Layout / Mockup Prototype**: Wireframe or UI screenshot showing all inputs, required indicators (`*`), filters, tables, pagination, toggles, buttons, and links.
2. **Screen Fields / Components Table** (3 columns):
   - For complex screens (e.g., List/Search/Management pages), organize rows using **bold-italic merged Field Group Header rows** (e.g., *`Search Fields`*, *`Data Table`*, *`Data Actions`*).
   - Mark required input fields with **`*`** in `Field Name` (e.g., `Name*`, `Type*`, `Email*`, `Password*`).
   - In **`Field Type`**, specify **both UI control and data type / length / constraint / selection mode** wherever applicable:
     - Inputs: `Text Box / String (20)`, `Text Box / Integer (>=0)`, `Password Box`, `Text Area / String (200)`, `Combo Box (Single-Choice)`, `On/Off button`, `Checkbox`, `Radio Button`, `Date Picker`, `File Upload`
     - Actions: `Button`, `Hyperlink`, `icon` (for row-level actions like `Edit`, `Activate`, `Deactivate`)
     - Display / Data Table columns: `Integer`, `Text`, `Date`, `Decimal`, `Label`
   - In **`Description`** (*Field description & data initializing design*), always specify:
     - **Data source / options** (e.g., *"Filled with the list of current active setting types"*, *"Values: All Statuses (default), Active, and Inactive"*)
     - **Default / initial value** (e.g., *"Default value is 'All Types'"*, *"Default value: blank"*, *"Default value: Active"*, *"Default value: the first type in the list"*)
     - **Conditional visibility** (e.g., `Activate`: *"Shown when the data status is inactive"*; `Deactivate`: *"Shown when the data status is active"*)
     - **Exact click / interaction behavior** (e.g., `Search` refreshes list with filters; `Reset` reverts edits to initial loaded values; `Add New` / `Edit` opens the Details page).

*Example — List/Search Screen (`Setting List`) with Field Groups:*

| Field Name | Field Type | Description |
| :--- | :--- | :--- |
| ***Search Fields*** | | |
| `Setting Type` | Combo Box<br>Single-Choice | Filled with the list of current active setting types.<br>Allow to filter the list by setting type; Default value is "All Types". |
| `Setting Status` | Combo Box<br>Single-Choice | Values: All Statuses (default), Active, and Inactive.<br>Allow to filter the list by status; Default value: "All Statuses". |
| `Search Phrase` | Text Box<br>String (30) | Allow to search using the name or map values.<br>Default value: blank. |
| `Search` | Button | Click to refresh the list with the defined filter(s) and search phrase. |
| `Add New` | Hyperlink | Click to open the Setting Details page for adding new setting (master data). |
| ***Data Table*** | | |
| `ID` | Integer | Auto-increased identifier of the setting. |
| `Name` | Text | Name of the setting. |
| ***Data Actions*** | | |
| `Edit` | icon | Click to open the Setting Details page for updating the relevant setting. |
| `Activate` | icon | Shown when the data status is inactive. Click to activate the relevant setting. |
| `Deactivate` | icon | Shown when the data status is active. Click to deactivate the relevant setting. |

### 5.2 `Database Access`
A 3-column table specifying which physical database tables (matching the project's actual database schema) the screen/function accesses, which **CRUD** operation(s) (`C` = Create, `R` = Read, `U` = Update, `D` = Delete — combine letters like **`RU`** or **`CRU`** when one table has multiple operations on the same screen), and the purpose of each access:

| Table | CRUD | Description |
| :--- | :---: | :--- |
| `Setting` | RU | Query the list of current settings from the database<br>Update status of a specific setting |

### 5.3 `SQL Commands`
Extract and document the **complete, clean, executable parameterized SQL sequence** actually executed by the screen/function in the codebase (DAO/Repository), following these strict rules:

1. **Chronological End-to-End Query Sequence**:
   - Number every query sequentially (`1/`, `2/`, `3/`, ...) with a concise English description on the header line explaining its exact purpose, followed by the SQL statement below. (If a screen only executes 1 query, still prefer `1/` for consistency.)
   - Cover the **full execution lifecycle** present in the code in order:
     1. **Pre-load queries** (e.g., loading dropdown options like room types/categories).
     2. **Pre-validation / Existence / Business-rule check queries** (e.g., checking duplicate names, checking active bookings/dependencies with `SELECT COUNT(*)`, verifying status/ownership).
     3. **Primary CRUD / Conditional branch queries** (e.g., hard delete vs. soft delete; update with new image vs. keeping current image). **Give each conditional branch its own numbered entry** and explicitly state the condition in its `N/` description—never lump multiple SQL statements under a single `1/` header.
     4. **Side-effect / Cleanup queries** (e.g., updating parent record timestamps, updating room availability status, deleting expired tokens).
     5. **Post-action reload queries** (if the controller re-queries the list/detail view after mutation).
2. **Exact Code-Faithful SQL Dialect & Formatting**:
   - Use exact table names, column names, `JOIN`/`LEFT JOIN` aliases, soft-delete filters (e.g., `Status <> ...`, `IsDeleted = 0`), `ORDER BY`, `LIKE ?`, hardcoded default/status values, and real DB functions from the codebase (e.g., `GETDATE()`, `GETUTCDATE()`, `SYSUTCDATETIME()`, `NOW()`).
   - Format multi-table `SELECT` / `JOIN` queries across multiple readable lines (`SELECT`, `FROM`, `JOIN`, `WHERE`, `ORDER BY`).
3. **1-to-1 Traceability with `Database Access`**:
   - Every table read, joined, inserted, updated, or deleted in `SQL Commands` MUST be listed with accurate `C/R/U/D` flags in the **5.2 `Database Access`** table right above it.
4. **Strict Prohibitions (Zero Copy-Paste Defects)**:
   - **NEVER** leave raw host-language string syntax in SQL (no Java/C# quotes `"`, `+`, `\n`, or string builder fragments).
   - **NEVER** reuse or copy-paste a mismatched `N/` description from another screen—each description must match the SQL statement immediately below it.
   - **NEVER** output broken SQL syntax (every placeholder `?`, comma, alias, and `WHERE` clause must be syntactically complete and valid).
5. **Concise, Readable Query Style (Keep Each Query Short)**:
   - Keep each individual SQL statement **concise and readable (~2–5 lines per query)** rather than dumping raw 20–40 line helper expressions (such as deeply nested `CASE WHEN` blocks, repeated `GROUP BY` over 10+ columns, or temporary-table side-effect scripts).
   - When a screen combines a main query with an aggregation or secondary check (e.g., room types + review averages, or room inventory + overlapping bookings), split them into separate short, clear numbered queries (`1/`, `2/`, `3/`, ...) while keeping 100% accurate real table names, column names, `?` parameters, and valid SQL syntax.

*Example:*
```sql
1/ Check if the room has any active or upcoming bookings before deletion
SELECT COUNT(*) AS ActiveBookingCount
FROM Bookings
WHERE RoomID = ? AND Status IN ('Pending', 'Confirmed', 'CheckedIn');

2/ Permanently delete room if no booking history exists
DELETE FROM Rooms
WHERE RoomID = ?;

3/ Soft-delete room by marking it inactive if historical bookings exist
UPDATE Rooms
SET Status = 'Inactive', UpdatedAt = GETDATE()
WHERE RoomID = ?;

4/ Reload active room list after deletion
SELECT r.RoomID, r.RoomNumber, r.Status, rt.TypeName, rt.BasePrice
FROM Rooms r
JOIN RoomTypes rt ON r.RoomTypeID = rt.RoomTypeID
WHERE r.Status <> 'Inactive'
ORDER BY r.RoomNumber ASC;
```
---

## Quality & Consistency Checklist (Self-Review Before Outputting)

1. **Traceability Between Requirement & Design Specs**:
   - Every Use Case in **Requirement Specifications** is cited accurately under `Related use cases:` in the corresponding **Design Specifications** section.
   - Every table and column referenced in **5.2 Database Access** and **5.3 SQL Commands** matches the project's actual database schema verbatim.
2. **Use Case Spec & Flow Integrity**:
   - Preconditions (`PRE-1`, `PRE-2`) are system-testable; Postconditions (`POST-1`, `POST-2`) describe successful end states.
   - Normal flow (`X.0`), Alternative flows (`X.Y` — successful alternatives with explicit branch-off & rejoin steps), and Exceptions (`X.Y.EZ` — `Y = 0` for normal flow, `Y > 0` for alternative flow `X.Y`) are numbered accurately and cross-referenced at the exact triggering steps.
   - The `Business Rules:` row in `a. Functional Description` lists **IDs only** (never full text), matching `b. Business Rules` (or shared repository IDs) 100%.
3. **UI Design Completeness**:
   - Complex screens use merged **Field Group Name** rows (`Search Fields`, `Data Table`, `Data Actions`); every input specifies data type/length/selection mode, required `*` marker, default/initial value, and conditional visibility where applicable.
4. **Interactive Use-Case Review & `.docx` Update Workflow (Project Standard)**:
   - When updating multiple Use Cases in an RDS `.docx` file, process **one Use Case per turn** rather than batching all Use Cases at once.
   - Present **only the complete Vietnamese draft tables** (`a. Đặc tả chức năng` & `b. Quy tắc nghiệp vụ`) in chat for user review first (do not dump the English version in chat, and **do NOT include a "Điểm cập nhật chính so với bản RDS gốc" / change-summary callout**), and **write the approved English specification into the `.docx` file only after explicit user approval**, preserving all OOXML namespaces, borders, fonts, and bold flow headers.