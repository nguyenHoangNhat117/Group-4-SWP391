---
name: sds-document
description: >-
  Standard guidelines, format, UML rules, and anti-patterns for creating and reviewing
  FPT University SDS (Software Design Specification — <SDS><DaQL> / Template 3) detailed
  Code Designs (Class Diagram, Class Specifications, Sequence Diagrams, and Database
  Queries). Activate whenever the user asks to write, generate, draw, update, or check
  an SDS document's Code Designs or its UML Class/Sequence diagrams.
---

# FPT University SDS Guide — Code Designs

Follow these exact structural, formatting, and UML principles (from the FPT University `<SDS><DaQL>` / Template 3 standard) whenever authoring, generating, or reviewing detailed **Code Designs** in an SDS document.

> **Language Convention**: Write all descriptions, method specifications, diagram labels, and captions in **English**, unless the user explicitly instructs otherwise.

---

## 1. Code Designs (Detailed Design per Feature / Use Case)

For **each `<Feature/Function Name>`** (mapped from a Use Case), include the intro sentence (*"Provide the detailed design for the function `<Feature/Function Name>`. It includes Class Diagram, Class Specifications, Sequence Diagram(s), and Database Queries."*) followed by **4 mandatory subsections (`a`, `b`, `c`, `d`)**:

### `a. Class Diagram`
- **Output Format**: Generate a valid **Draw.io (mxGraph XML)** file (`UC-XX_class.drawio`) and export a crisp `.png` image directly—do **not** output PlantUML scripts.
- Present a UML Class Diagram containing **only the classes and interfaces participating in this specific feature** (do **not** put raw SQL database tables inside the Class Diagram).
- Compartments for each class:
  1. **Header**: Class name (for interfaces, place `<<Interface>>` above the interface name).
  2. **Attributes**: Visibility (`-` private, `#` protected, `+` public) + `attributeName: Type` (including injected DAO/Service/EntityManager dependencies).
  3. **Methods**: Visibility (`+` / `-`) + `methodName(paramName: ParamType, ...): ReturnType`.
- Standard UML Relationships:
  - **Inheritance (Generalization / Extends)**: Solid line with hollow triangle arrowhead (`───▷`), e.g., subclass extending a base class (`BaseController`, `BaseDao`, `BaseBean`, `DBContext`).
  - **Realization (Implements)**: Dashed line with hollow triangle arrowhead (`- - -▷`) from implementation class (`*DAOImpl`, `*ServiceImpl`) to `<<Interface>>`.
  - **Dependency**: Dashed line with open arrow (`- - ->`) when a class uses/references another class (e.g., `Controller` using `DAO`/`Utils`/`Model`, or `Filter` using `DAO`/`Model`).
  - **Association**: Solid line with open arrow (`───>`) representing structural links/fields held between classes.
  - **Aggregation**: Solid line with hollow diamond arrowhead (`◇───`) placed on the container/whole class side.

### `b. Class Specifications`
- **Scope (Strictly match standard convention)**: Specify **only the feature's processing and data-access classes (`Controller` / `Servlet`, `Service`, `DAO` / `DAOImpl`)** in `b. Class Specifications`. Omit pure `Model`/`DTO` getter/setter tables and omit generic infrastructure classes (`DBContext`, `EntityManager`), even though those classes appear in `a. Class Diagram` and `c. Sequence Diagram(s)`.
- **Format per class**:
  - Heading: **`<ClassName> Class`** (optionally followed by sub-label **`Class Methods`**).
  - 3-column specification table with a light-peach/orange header background (`#FCE4D6` / `#FBE4D5`):

| No | Method | Description |
| :--- | :--- | :--- |
| 01 | `methodName(ParamType param1, ParamType param2)` | 1–2 natural English sentences concisely describing the inputs, core business/coordination logic, and outputs. |

- **Strict `Method` Column Format**: Write **ONLY** `methodName(ParamType paramName)` (e.g., `getActiveRoomTypeById(int id)`). **NEVER** include access modifiers (`public`, `private`, `protected`), `static`, or return types (`void`, `int`, `List<...>`).
- **Strict `Description` Column Style**: Write concisely as **1–2 natural English sentences** explaining inputs, core processing, and outputs. **NEVER** use mechanical labels (`Inputs: / Outputs: / Processing:`), and **NEVER** paste raw SQL statements, HTTP headers, or overly granular code details (raw SQL belongs exclusively in `d. Database Queries`).
- **Method Selectivity**: Include **only the feature's primary business and coordination methods**. Omit trivial parsing/utility helpers (e.g., `number(...)`) and low-level `ResultSet` mapping helpers (e.g., `mapRoomType(ResultSet)`, `mapReview(ResultSet)`).
- Number rows consistently (`01`, `02`, ... or `1`, `2`, ...).
- Ensure 100% signature consistency: every method listed in `b. Class Specifications` must match `a. Class Diagram` and the calls in `c. Sequence Diagram(s)` (without trivial helpers appearing in one section and omitted in another).

### Draft Review Workflow Note
- When presenting drafts for review, verify everything silently against the real codebase and **do not** include a verbose "source-code comparison notes" block in the draft output.

### `c. Sequence Diagram(s)`
- **Output Format**: Generate valid **Draw.io (mxGraph XML)** files (`UC-XX_seq.drawio`, plus `UC-XX_seq_2.drawio` when split) and export crisp `.png` images directly—do **not** output PlantUML scripts.
- Models a single time-ordered interaction scenario mapped from a Use Case.
  - **Horizontal axis**: Participating objects/entities (`Participants`).
  - **Vertical axis**: Time flowing downward (`↓` forward in time).
- **Compactness & A4 Readability Rules (MANDATORY)**:
  1. **Maximum 7–8 Lifelines per Diagram**: Keep each Sequence Diagram to **at most 7–8 lifelines** so text remains large and legible when inserted onto an A4 Word page (minimum font size **`12px`**, activation bar width **`12px`**). When a feature invokes many secondary DAOs, use a **`ref` frame** (Slide 13 standard) or split into **2 concise diagrams** (Diagram 1 for the main flow referencing Diagram 2 for secondary sub-flows).
  2. **Omit Private Internal Self-Calls**: Do **not** draw self-call arrows for internal `private` controller/DAO helpers (e.g., `showRoomPreview`, `setRoomDetails`, `setRoomReviews`, `getRoomTypeById`, `defaultsByType`). Model only cross-class interactions along the primary chain: `Actor → *View → *Servlet → *DAO → Model/DTO → DBContext → Database`.
  3. **No Repetitive `getConnection()` / `return conn` Steps**: Consolidate database access cleanly as `DAO → DBContext (Execute query) → Database (Select/Insert/Update/Delete) → Return result → Return result`.
  4. **Concise Arrow Labels & Single `alt` per Condition**: Write short, clear action/method names on arrows (never raw SQL strings or long type signatures; font ≥ `12px`). Never draw two redundant `alt` frames for the same found/not-found condition—merge them into one clean `alt` block.
  5. **Mandatory Activation Bars on Every Callee**: Every participant receiving a call (including every `DAO`, `Model`/`DTO`, `DBContext`, and `Database`) **MUST** have a clearly visible **Activation Bar** spanning from its incoming call arrow past its final outgoing return arrow.
- **Participant Ordering (Left → Right)**:
  `Actor` (stick figure) → `<Feature>View` (UI boundary) → `<Feature>Controller` (or `*Servlet`) → `Filter` / `BaseController` (if applicable) → `<Feature>Service` (if used) → `<Feature>DAO` / `<Feature>DAOImpl` → `<Entity>DTO` / `Model` → `DBContext` / `EntityManager` / `Utils` → `Database` (cylinder icon).
  - Order lifelines cleanly so call arrows cross as few inactive lifelines as possible.
- **Object Representation & Lifetime Rules**:
  - **Object Box & Lifeline**: Rectangle with a vertical dashed lifeline representing the object's lifespan during the scenario.
  - **UML Object Labels**: Standard underlined formats are `objectName:ClassName` (named object), `:ClassName` (anonymous object), or `objectName` (object of unknown class)—include the instance name only when it clarifies the diagram; consistent plain class/component names inside boxes are also acceptable across the document.
  - **Object Creation**: Arrow labeled `new` pointing to the newly created object box, placed **lower** vertically than objects existing at the start of the scenario.
  - **Object Deletion**: `X` mark at the bottom of an object's lifeline (note: Java objects are garbage-collected and do not require explicit deletion unless modeling explicit resource cleanup).
- **Strict Message, Arrow & Activation Rules**:
  1. **Label Placement**: Write the message/method name and arguments **above** the horizontal arrow pointing to the receiving object.
  2. **Golden Return Rule**: *Every request message sent to another lifeline MUST have a corresponding return message (`< - - -`) returning the result/status back before control finishes.*
  3. **Arrow Notation**:
     - **Found message** (optional entry): Solid arrow starting from a filled black dot (`●───▶`) when the initiator is unattached.
     - **Synchronous call**: Solid line + **solid filled** triangle arrowhead (`───▶`).
     - **Asynchronous call**: Solid line + **open/stick** arrowhead (`───>`).
     - **Return message**: **Dashed** line + **open/stick** arrowhead (`< - - -`).
     - **Self-call** (e.g., internal validation or helper call): Solid arrow looping back onto a nested activation bar on the same lifeline.
  4. **Hierarchical Numbering**: Number every message sequentially (`1.`, `2.`, `2.1.`, `3.`, ..., and inside `alt`/`opt`/`loop` branches use dotted sub-numbers such as `11.1.`, `11.1.1.`, `11.1.2.` vs `11.2.`, `11.2.1.`, `11.2.2.`; or consistent `1 :`, `2 :` numbering throughout).
  5. **Activation Bars (Execution Occurrences)**: Draw vertical activation rectangles on lifelines ONLY while the participant is actively executing. An activation bar **must remain active** until its final return arrow is sent—never terminate an activation bar above a return arrow originating from it.
- **Combined Fragments (Frames) & Diagram Linking**:
  - **`opt [condition]`**: Single-branch conditional (`if` without `else`), e.g., `opt [invalid data]` → display validation error to Actor.
  - **`alt` frame**: Multi-branch conditional (`if / else`), with `[condition 1]` and `[condition 2]` (or `[else]`) **separated by a horizontal dashed line**. Cascade return messages cleanly back through `DAO` → `Controller` → `View` → `Actor` in each branch, ensuring each branch displays the matching success or failure message.
  - **`loop [condition]`**: Iteration (`for` / `while`). **Always** write a clear, valid single-bracket `[condition]` guard next to `loop` (e.g., `[for each row in ResultSet]`). An `alt` frame may be nested inside a `loop` frame when conditional logic executes per item.
  - **`ref` frame / Diagram Linking**: If a sequence diagram is too large or reuses another sub-flow, split it using either:
    - A **`ref` frame** naming the target diagram (with incoming call and return arrows), OR
    - An arrow pointing to a **comment/note box** (e.g., `"The flow is continued in Diagram 2."`).

### `d. Database Queries`
- Provide the exact, clean SQL statements (`SELECT`, `INSERT`, `UPDATE`, `DELETE`) executed by the DAO/Repository methods implementing this feature/screen.
- Use exact table and column names matching the project's actual database schema and parameterized placeholders (`?` or `:paramName`) rather than hardcoded literal values.

---

## 2. Critical Anti-Patterns ("Trường hợp sai") — NEVER Do These

1. **Inconsistent View / Participant Naming (Slide 17 error)**:
   - **Wrong**: Naming a UI lifeline `HomePage` in one diagram while using `*View` (e.g., `RegisterView`, `ManagementView`) elsewhere, or breaking the project's naming convention.
   - **Right**: Enforce one consistent naming convention for all UI boundaries and components across the entire SDS.
2. **Missing `[condition]` Guard, Double Brackets, or Batch Actions Inside `loop` (Slide 18 error)**:
   - **Wrong**: Drawing a `loop` frame with no `[condition]` guard, using double brackets `[[...]]` on `alt`/`opt`/`loop`, or describing batch conversion ("Converts entities to DTO list") inside a per-item loop.
   - **Right**: Every `loop`, `opt`, and `alt` operand MUST have an explicit single-bracket guard `[condition]` (e.g., `loop [for each record in ResultSet]`), and messages inside the loop must represent **one single iteration** (instantiating/adding one DTO item).
3. **Invalid `loop` on Single-Object Lookup or Mismatched Return Type (Slide 19 error)**:
   - **Wrong**: Wrapping a single-record lookup (by PK / unique key) inside `loop [instance is not null]`, or returning a `list` for a single-record query.
   - **Right**:
     - **Single-record lookup**: **NO `loop`**! Use `alt` (`[record is null]` → return `null` / show not-found message vs `[record is not null]` → instantiate 1 DTO once and return that single DTO).
     - **Multi-record list/search query**: Use `loop [for each row in ResultSet]` to instantiate each DTO and add it to the list, then return the list **after** the `loop` frame closes while the DAO activation bar is still active.
4. **Swapped / Copy-Pasted Messages & Broken Activation Bars (Slides 16 & 19 errors)**:
   - Never swap success and failure messages inside `alt` branches (e.g., showing a success message under `[unsuccessfully]`).
   - Never copy-paste unrelated error text from another feature (e.g., a delete error message inside a search scenario).
   - Never send a call or return arrow from a lifeline after its activation bar has already terminated.
5. **Diagramming-Tool Artifacts & Orphan/Empty Arrows (Template 3 sample defects)**:
   - Never leave default tool-generated prefixes on Actor/participant labels (e.g., `Lifeline2: Administrator` → write only `Administrator`).
   - Never leave blank or orphan message labels/arrows (e.g., an empty self-call like `12 :` on an Actor lifeline).