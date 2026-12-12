---
name: rds-document
description: >-
  Standard guidelines, principles, format, diagram notations, and table templates for
  creating and reviewing FPT University RDS (Requirement & Design Specification — Template 2,
  <RDS><DaQL>) documents, including Use Cases Diagram, Screens Flow, System High Level Design
  (ERD, Database Design, Code Packages), Requirement Specifications (Functional Description &
  Business Rules), and Design Specifications (UI Design, Database Access, SQL Commands).
  Activate whenever the user asks to write, generate, draw, update, or review an RDS document
  or any of its sections/diagrams.
---

# FPT University RDS (Requirement & Design Specification) Guide

Follow these exact structural, formatting, diagramming, and specification rules (from the FPT University `<RDS><DaQL>` / Template 2 – RDS standard) whenever authoring, generating, or reviewing an RDS document.

> **Language Convention**: Write all table contents, use case specifications, screen flows, field descriptions, and diagram labels in **English** (matching the official `<RDS><DaQL>` examples), unless the user explicitly instructs otherwise.

---

## Overall RDS Document Structure

An RDS document consists of **4 core parts** (with **Requirement Specifications** and **Design Specifications** detailing the functional and technical design per Use Case / Screen):

1. **Section 1: Use Cases Diagram** (Actors, Use Case Diagram(s), Use Case List)
2. **Section 2: Screens Flow** (`2.1` Screens Flow Diagram, `2.2` Screen Descriptions, `2.3` Screen Authorization, `2.4` Non-UI Functions)
3. **Section 3: System High Level Design** (`3.1` ERD, `3.2` Database Design & Table Descriptions, `3.3` Code Packages & Package Descriptions)
4. **Section 4 & 5: Requirement Specifications & Design Specifications**
   - **Requirement Specifications** (per Use Case: `a. Functional Description` & `b. Business Rules`)
   - **Design Specifications** (per Screen/Function: Brief Description + Related UC, `UI Design` Mockup & Field Table, `Database Access` CRUD Table, `SQL Commands`)

---

## 1. Use Cases Diagram

### 1.1 Actors Identification & Actor Description Table
- **Definition**: An actor is an external person, another software system (e.g., `Google Authentication Service`, `VNPay`, `Payroll System`), or a hardware device that interacts with the system to perform a use case.
- **Guiding Questions to Identify Actors**:
  - Who (or what) is notified when something occurs within the system?
  - Who (or what) provides information or services to the system?
  - Who (or what) helps the system respond to and complete a task?
- **Actor Generalization**: When multiple specialized actors share common use cases of a base actor, connect child actors to the parent actor using a **Generalization arrow** (solid line with hollow triangle arrowhead `───▷`), e.g., `Undergraduate Students`, `Master Students`, `Visiting Students` `───▷` `Students`.
- **Actors Table Format** (3 columns):

| # | Actor | Description |
| :- | :--- | :--- |
| 1 | `Guest` | Detailed description of who this actor is (e.g., unregistered visitor) and all high-level capabilities they can perform in the system. |
| 2 | `<Role / External System>` | Clear explanation of role scope, how the actor obtains this role, and key permissions/interactions. |

### 1.2 Use Case Diagram Rules & UML Notations
- **Use Case Naming Rule**: **ALWAYS write Use Case names in `Verb + Object` form** using strong, descriptive verbs that clearly express user value (e.g., `View Categories`, `Search Products`, `Sign in with Google`, `Manage family background`, `Upload child health record`).
- **Standard UML Notations**:
  - **Actor**: Stick figure placed **outside** the System Boundary (primary human actors on the left; secondary/external service actors on the right).
  - **System Boundary**: Rectangular frame enclosing all system use cases, labeled at the top center with the **System Name** (e.g., `Phone Store Website`, `AutiCare system`).
  - **Use Case**: Oval placed **inside** the System Boundary, labeled with `UC-<ID> <Verb + Object>` (or `<Verb + Object>`). For complex use cases with extensions, an optional horizontal divider inside the oval can list **`Extension Points`**.
  - **Association**: Solid line (no arrowhead) linking an `Actor` to a `Use Case`.
  - **Generalization (`───▷`)**: Solid line with a hollow triangle arrowhead pointing from a specific child actor/use case to a general parent actor/use case (e.g., `UC-2.1 Sign in with Google ───▷ UC-2 Sign in`; or sub-UCs `UC-10.1 View ...` generalizing to parent `UC-10 Manage ...`).
    - *Large-System Grouping Tip*: When a parent management Use Case (e.g., `UC-10 Manage family background`) has standard Create/Update/Delete sub-operations, the diagram may show key sub-UCs alongside a `CRUD` / `CUD` / `UD` summary box generalizing to `UC-10` to keep the diagram readable, while **expanding every atomic sub-UC (`UC-10.1`, `UC-10.2`, `UC-10.3`, `UC-10.4`)** in the Use Case Summary Table below.
  - **`<<Include>>` (`- - ->`)**: Dashed arrow with open arrowhead labeled `<<Include>>` (or `<<include>>`), pointing **from the base Use Case to the mandatory included Use Case** (e.g., authenticated features `- - <<include>> - -> UC-2 Sign in`).
  - **`<<Extend>>` (`- - ->`)**: Dashed arrow with open arrowhead labeled `<<Extend>>` (or `<<extend>>`), pointing **from the optional/conditional extending Use Case to the base Use Case**.

### 1.3 Use Case List / Summary Table
Provide a 4-column table (blue header `#4F81BD` with white bold text) listing all atomic Use Cases:

| ID | Feature | Use Case | Use Case Description |
| :--- | :--- | :--- | :--- |
| `UC-10.1` | Manage Family background | View family background for homepage | Concise description of the outcome delivered by this use case. |
| `UC-10.2` | Manage Family background | Add family background for homepage | ... |
| `UC-10.3` | Manage Family background | Update family background | ... |
| `UC-10.4` | Manage Family background | Delete family background | ... |

---

## 2. Screens Flow

### 2.1 Screens Flow Diagram
Shows the system screens and navigation relationships among screens (either system-wide or separated per Actor/Role, e.g., `Screen Flow of Customer`, `Screen Flow of Admin`).
- **Node Shapes & Visual Conventions**:
  - **Normal flat screen**: **Rectangle** box containing the screen name (e.g., `Home Page`, `Login`, `List Products`, `Product Detail`, `Profile`, `View Cart`, `Checkout`).
  - **Pop-up / Modal screen**: **Oval** shape (e.g., `Import Order` modal/pop-up).
  - **Screen with multiple information tabs** (e.g., `Order Details`) or special visual categories: Distinct multi-tab box or formatted text/background color (include a clear legend whenever custom shapes/colors are used).
- **Navigation / Transition Arrows**:
  - Connect screens with directed solid arrows (`───▶`).
  - **Mandatory Action Labels**: Every arrow MUST be labeled with the exact UI trigger or system condition causing the transition (e.g., `Click "Login" in header`, `Login Success`, `Click product name`, `Click "View Detail" button`, `Click "Edit Profile" in content panel`, `Click "Buy" button`).

### 2.2 Screen Descriptions
4-column summary table (blue header `#4F81BD`) mapping features/actions to screens:

| # | Feature | Screen | Description |
| :- | :--- | :--- | :--- |
| 1 | View list role | Setting List | Brief description of what the screen/feature displays and enables the user to do. |
| 2 | Add new | Setting List | ... |
| 3 | Edit role | Setting List | ... |
| 4 | Active/Deactive | Setting List | ... |

### 2.3 Screen Authorization
A Role-Based Access Control (RBAC) matrix table (blue header `#4F81BD`) mapping **Screens** and their **indented Screen Activities/Functions** against every **Role** in the system:

| Screen/Function | Role-Name1 | Role-Name2 | Role-Name3 | ... |
| :--- | :---: | :---: | :---: | :---: |
| **`<<Screen Name1>>`** | X | | X | X |
| &nbsp;&nbsp;&nbsp;&nbsp;`<<Screen Activity>>` | | | X | X |
| **`Setting List`** | X | | X | |
| &nbsp;&nbsp;&nbsp;&nbsp;`View list role` | X | | | |
| &nbsp;&nbsp;&nbsp;&nbsp;`Add new` | | | X | |
| &nbsp;&nbsp;&nbsp;&nbsp;`Edit role` | | | X | |
| &nbsp;&nbsp;&nbsp;&nbsp;`Active/Deactive` | | | X | X |

- **Formatting Rules**:
  - List the **Screen Name** as a parent row, followed immediately by its **indented sub-functions / screen activities**.
  - Mark **`X`** for permitted access; leave unauthorized cells blank.
  - Consistency check: If a role has **`X`** on any sub-activity of a screen, make sure its access to the parent screen row and the Use Case Diagram / Actor permissions match consistently.

### 2.4 Non-UI Functions
Document all system functions that **have no UI (are not screens)**—such as **batch/cron jobs, scheduled background tasks, email/notification services, webhooks, or external third-party API integrations** (e.g., VNPay callback, auto-closing expired subscriptions):

| # | Feature | System Function | Description |
| :- | :--- | :--- | :--- |
| 1 | Email Verification | Verified email | The system authenticates the user's email token to grant permission to log into the system. |
| 2 | Payment | Upgrade service in VNPay (External) | Processes external payment gateway verification and upgrades the user's package. |
| 3 | Subscription Expiry Job | Auto-closing/reopening resources | Detailed business behavior of the background job or automated system service. |

---

## 3. System High Level Design

### 3.1. ERD (Conceptual Entity-Relationship Diagram)
- Present a **Chen-style Conceptual ERD** illustrating high-level domain entities and their business relationships:
  - **Entities**: **Rectangles** containing entity names (`user`, `account`, `owner`, `staff`, `room`, `paymentBill`, etc.).
  - **Relationships**: **Diamonds** containing verb phrases (`has`, `belongs to`, `manage`, `own`, `write`, `pay`, `make`, `applies to`, `references`), or **`ISA` Triangles** for inheritance/specialization (`account` — `ISA` → `owner`, `staff`).
  - **Cardinality Markers**: Explicit `1` (`|`) and Many (`<` crow's foot) markers on relationship lines.
  - Keep column lists out of dense Chen ERDs so entity relationships stay legible; full physical columns belong in **3.2 Database Design**.

### 3.2. Database Design (Physical Diagram & Table Descriptions)
1. **Physical Database Diagram**:
   - Relational schema diagram showing all physical tables, column names, **Primary Key icons (`🔑`)** (including composite PKs on junction tables), and **Foreign Key relationship lines** with explicit **`1` (key)** to **`∞` (many)** cardinality markers.
   - Include a centered, numbered figure caption below the diagram: *`Figure X. <System/Module> database`*.
2. **Table Descriptions**:
   - Provide a 3-column table (light-peach header `#FCE4D6`, numbered `01`, `02`, ...) listing every physical table, its purpose, PKs, FKs, and typed attributes:

| No | Table | Description |
| :- | :--- | :--- |
| 01 | `Account` | Brief description of the table's purpose.<br>- **Primary keys**: `account_id: uniqueidentifier` (or `int`)<br>- **Foreign keys**: `role_id: int`<br>- **Attributes**:<br>&nbsp;&nbsp;• `create_date: datetime`<br>&nbsp;&nbsp;• `email: nvarchar(MAX)`<br>&nbsp;&nbsp;• `hash_password: nvarchar(MAX)`<br>&nbsp;&nbsp;• `full_name: nvarchar(MAX)`<br>&nbsp;&nbsp;• `status: bit`<br>&nbsp;&nbsp;• ... |

### 3.3. Code Packages
1. **Package Diagram & Naming Conventions**:
   - Draw the **UML Package Diagram** (tabbed folder notation) for the system (or each sub-system), grouping packages cleanly by architectural layer (e.g., `Controller`/`Api`, `Filter`, `Service`/`Application`, `DAO`/`Repository`/`Persistence`, `Model`/`DTOs`, `Constant`, `Helper`/`Util`, `DbContext`/`Infrastructure`).
   - Connect dependent packages using **dashed arrows (`- - ->`)** labeled with **`<<Import>>`** or **`<<Access>>`**.
   - Explicitly explain the architecture and state the **package and class naming conventions** for each package.
2. **Package Descriptions Table** (light-peach header `#FCE4D6`, numbered `01`, `02`, ...):

| No | Package | Description |
| :- | :--- | :--- |
| 01 | `<package_name>` | Clear explanation of what classes/interfaces live in this package and their responsibilities. |
| 02 | `<package_name_2>` | ... |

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
| **Frequency of Use:** | Quantitative usage estimate per unit of time & peak load (throughput / concurrency indicator). |  |  |
| **Business Rules:** | **Identifiers ONLY** (e.g., `BR-1, BR-2, BR-3` or `FR1, FR2, FR3`). **Never paste full rule text here**—keep full definitions in `b. Business Rules` or the shared Business Rules repository. |  |  |
| **Other Information:** | Quality attributes (NFRs), associated functional rules outside the dialog flow (e.g., cancellation/default-value rules), and **systemic failure handling** (timeout/network loss: state whether DB/external changes are rolled back, completed, partially completed with known state, or undetermined). |  |  |
| **Assumptions:** | Explicit assumptions regarding this use case or how it executes (e.g., expected usage ratios, operational constraints). |  |  |

#### Strict Authoring & Numbering Rules (`Functional Description Contents`)
0. **Black-Box Business Language & UI-Realism Rule (CRITICAL)**:
   - Section II (`Requirement Specifications`) MUST be written in **business / user-observable terms** (Actor ↔ System behavior), **NEVER** exposing internal implementation identifiers such as Servlet/DAO/Java class & method names (`HomeServlet`, `RoomTypeDAO.getAllActive()`), raw database column/table names (`IsActive = 1`, `PricePerNight`), JSP file paths (`/WEB-INF/...`), HTTP method/query strings (`GET /details?action=preview`), or Java exception class names (`SQLException`).
   - Avoid narrow technical UI widget jargon where plain domain wording is clearer (e.g., write *"room type cards with Previous/Next navigation controls"* rather than *"carousel container"*).
   - Always inspect both the **backend code AND the JSP/JS UI controls** to guarantee 100% behavioral accuracy, then express those real rules in clean domain language. Reserve technical code/SQL/endpoint details for **Section III (Design Specifications)** and **SDS**.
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
7. **Frequency of Use**: Give an actionable volume/concurrency estimate whenever relevant (e.g., *"Approximately 300 users, average of one usage per day. Peak usage load is between 9:00 A.M. and 10:00 A.M. local time."*).
8. **Business Rules**: In table `a`, list **only rule IDs**. Define UC-specific rules in table `b. Business Rules` right below.

### `b. Business Rules` Table
Provide only the **true business rules** (domain policies, eligibility constraints, validation rules, pricing/refund formulas, security/lockout policies, visibility policies) **applied to this use case**.
- **NEVER** put UI layout descriptions (what fields/buttons/cards look like) into `b. Business Rules`—UI details belong in Section III (`Design Specifications -> UI Design`).
- Prefer reusing existing project `BR-XX` IDs from the document's shared Business Rules repository (e.g., Appendix IV.3) whenever applicable; only define new UC-exclusive rules when a real business constraint is not already covered. If no UC-exclusive rules need to be defined locally, write **`None`**.

| ID | Business Rule | Business Rule Description |
| :--- | :--- | :--- |
| `BR1` *(or `FR1`)* | Password Encoding | User's password must be encoded/hashed (e.g., BCrypt/SHA-256/MD5 per project standard). |
| `BR2` *(or `FR2`)* | Invalid Logging In | User cannot be authenticated if:<br>• Login credentials are incorrect<br>• Account has not been verified<br>• Account has been locked or blocked |
| `BR3` *(or `FR3`)* | Account Locking | If user inputs wrong login details 6 times continuously, the account is locked for 30 minutes. |

*(Ensure the ID prefix used here—`BR` or `FR`—matches the `Business Rules:` row in `a. Functional Description` 100%.)*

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
A 3-column table specifying which physical database tables (matching **Section 3.2**) the screen/function accesses, which **CRUD** operation(s) (`C` = Create, `R` = Read, `U` = Update, `D` = Delete — combine letters like **`RU`** or **`CRU`** when one table has multiple operations on the same screen), and the purpose of each access:

| Table | CRUD | Description |
| :--- | :---: | :--- |
| `Setting` | RU | Query the list of current settings from the database<br>Update status of a specific setting |

### 5.3 `SQL Commands`
Provide the exact, numbered (`1/`, `2/`, ...) parameterized SQL statements (`SELECT`, `INSERT`, `UPDATE`, `DELETE` with `?` placeholders) corresponding 1-to-1 with each item in the **Database Access** table and using the exact table/column names from **Section 3.2 Database Design**:

```sql
1/ Query the list of current settings from the database
SELECT setting_id, setting_name, mapped_values, type_id, display_order, status
FROM setting
WHERE (setting_type = ?) AND (status = ?) AND (setting_name LIKE ?)

2/ Update status of a specific setting
UPDATE setting SET status = ? WHERE setting_id = ?
```

---

## 6. Quality & Consistency Checklist (Self-Review Before Outputting)

1. **Cross-Section Traceability**:
   - Every Actor in **Use Case Diagrams** appears in the **Actors Table** and (if UI-facing) in **2.3 Screen Authorization**.
   - Every Use Case (`Verb + Object`) maps cleanly to **2.2 Screen Descriptions** (or **2.4 Non-UI Functions**), has a **4. Requirement Specification**, and is cited under `Related use cases:` in **5. Design Specifications**.
   - Every table and column referenced in **5.2 Database Access** and **5.3 SQL Commands** exists verbatim in **3.2 Database Design**.
2. **Notation Accuracy**:
   - `<<include>>` arrow points **toward** the mandatory included UC; `<<extend>>` arrow points **toward** the base UC; Generalization (`───▷`) points **toward** the parent Actor/UC.
   - Screens Flow uses **Rectangles** for normal screens, **Ovals** for pop-ups/modals, and **action labels on every transition arrow**.
   - Conceptual **3.1 ERD** uses **Chen notation** (rectangles + diamonds), whereas **3.2 Database Design** uses **Physical Relational Schema** tables (with PK icons + `1` to `∞` FK lines + `Table Descriptions`).
3. **Use Case Spec & Flow Integrity**:
   - Preconditions (`PRE-1`, `PRE-2`) are system-testable; Postconditions (`POST-1`, `POST-2`) describe successful end states.
   - Normal flow (`X.0`), Alternative flows (`X.Y` — successful alternatives with explicit branch-off & rejoin steps), and Exceptions (`X.Y.EZ` — `Y = 0` for normal flow, `Y > 0` for alternative flow `X.Y`) are numbered accurately and cross-referenced at the exact triggering steps.
   - The `Business Rules:` row in `a. Functional Description` lists **IDs only** (never full text), matching `b. Business Rules` (or shared repository IDs) 100%.
4. **UI Design Completeness**:
   - Complex screens use merged **Field Group Name** rows (`Search Fields`, `Data Table`, `Data Actions`); every input specifies data type/length/selection mode, required `*` marker, default/initial value, and conditional visibility where applicable.
5. **Interactive Use-Case Review & `.docx` Update Workflow (Project Standard)**:
   - When updating multiple Use Cases in an RDS `.docx` file, process **one Use Case per turn** rather than batching all Use Cases at once.
   - Present **only the complete Vietnamese draft tables** (`a. Đặc tả chức năng` & `b. Quy tắc nghiệp vụ`) in chat for user review first (do not dump the English version in chat), and **write the approved English specification into the `.docx` file only after explicit user approval**, preserving all OOXML namespaces, borders, fonts, and bold flow headers.
