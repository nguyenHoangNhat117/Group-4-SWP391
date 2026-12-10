---
name: sds-document
description: >-
  Standard guidelines, format, UML rules, and anti-patterns for creating and reviewing
  FPT University SDS (Software Design Specification — <SDS><DaQL>) documents, including
  Code Packages, Database Design, and detailed Code Designs (Class Diagram, Class
  Specifications, Sequence Diagrams, and Database Queries). Activate whenever the user
  asks to write, generate, draw, update, or check an SDS document or its UML Class/Sequence
  diagrams. (For RDS / Requirement & Design Specification <RDS><DaQL>, also load rds-document.)
---

# FPT University SDS Specification Guide

Follow these exact structural, formatting, and UML principles (from the FPT University `<SDS><DaQL>` standard) whenever authoring, generating, or reviewing an SDS document.

---

## 1. Overall SDS Document Structure

### Part I. System High Level Design
1. **1. Code Packages**
   - **Overall Package Diagram**: Draw a UML Package Diagram for the system (or each sub-system) using tabbed folder packages grouped by architectural layers (e.g., `Controller`/`Api`, `Service`/`Application`, `DAO`/`Repository`/`Persistence`, `Model`/`DTO`, `Util`/`Helper`, `DBContext`/`Infrastructure`).
   - **Package Dependencies**: Connect packages with dashed arrows (`- - ->`) annotated with UML stereotypes `<<Import>>` or `<<Access>>` pointing toward the depended-on package.
   - **Package Description & Naming Conventions**: Include:
     - Explanation & summary table describing each package's responsibility.
     - Explicit **package, class, interface, view, and object naming conventions** for every layer (must be strictly obeyed across all diagrams in Part II).

2. **2. Database Design**
   - **ERD / Physical Database Diagram**: Show all tables with table names in headers, full column lists, Primary Key icons (`PK` / key symbol, including composite PKs), and Foreign Key relationship lines with explicit cardinality (`1` on parent PK side to `∞` / `*` on child FK side).
   - **Caption**: Numbered figure caption centered below the diagram (e.g., `Figure X. <System/Module> database`).

---

### Part II. Code Designs (Detailed Design per Feature / Use Case)

Before designing individual features, lock down the **project architecture** and **naming conventions** so every feature uses identical layer patterns.

For **each `<Feature/Function Name>`** (mapped from a Use Case), include the intro sentence (*"Provide the detailed design for the function `<Feature/Function Name>`. It includes Class Diagram, Class Specifications, Sequence Diagram(s), and Database Queries."*) followed by **4 mandatory subsections (`a`, `b`, `c`, `d`)**:

#### `a. Class Diagram`
- Present a UML Class Diagram containing **only the classes and interfaces participating in this specific feature** (do **not** put raw SQL database tables inside the Class Diagram).
- Compartments for each class:
  1. Header: Class name (for interfaces, place `<<Interface>>` above the interface name).
  2. Attributes: Visibility (`-` private, `#` protected, `+` public) + `attributeName: Type` (including injected DAO/Service/EntityManager dependencies).
  3. Methods: Visibility (`+` / `-`) + `methodName(paramName: ParamType, ...): ReturnType`.
- Standard UML Relationships:
  - **Realization (Implements)**: Dashed line with hollow triangle arrowhead (`- - -▷`) from `XyzDAOImpl` / `XyzServiceImpl` to `<<Interface>> XyzDAO` / `XyzService`.
  - **Inheritance (Extends)**: Solid line with hollow triangle arrowhead (`───▷`), e.g., `XyzDAO` extending `DBContext`.
  - **Association / Dependency**: Solid line with open arrow (`───>`) from `Controller` to `Service`/`DAO`, and from `DAO`/`Service`/`Controller` to `DTO`/`Model`.

#### `b. Class Specifications`
- **Confirmed Project Convention**:
  - **Language**: Write all descriptions, method specifications, diagram labels, and captions in **English**.
  - **Scope (Strictly match Slide 15)**: Specify **only the feature's processing classes (`Controller` / `Servlet`, `Service`, `DAO` / `DAOImpl`)** in `b. Class Specifications`. Omit pure `Model`/`DTO` getter/setter tables (like `AccountDTO` in Slide 14–15) and omit generic `DBContext` infrastructure tables (like `EntityManager` in Slide 14–15), even though those DTOs and `DBContext` appear in `a. Class Diagram` and `c. Sequence Diagram(s)`.
- Format per class:
  - Heading: **`<ClassName> Class`** (optionally followed by sub-label **`Class Methods`**)
  - 3-column specification table with a light-peach/orange header background (`#FCE4D6` / `#FBE4D5`):

| No | Method | Description |
| :--- | :--- | :--- |
| 1 (or 01) | `methodName(Type param1, Type param2)` | Detailed description of the method, clearly stating **inputs**, **outputs**, and **internal method processing** (validation, algorithm, helper/DB calls, error handling). |

- Ensure 100% signature consistency: every method listed in `b. Class Specifications` must match `a. Class Diagram` and the calls in `c. Sequence Diagram(s)`.

#### `c. Sequence Diagram(s)`
- Models the time-ordered interaction for the feature's scenario(s).
- **Participant Ordering (Left → Right)**:
  `Actor` (stick figure, e.g., `Guest`, `Customer`, `Admin`) → `<Feature>View` (UI boundary) → `<Feature>Controller` (or `*Servlet`) → `<Feature>Service` (if used) → `<Feature>DAO` / `<Feature>DAOImpl` → `<Entity>DTO` / `Model` → `DBContext` / `EntityManager` → `Database` (cylinder icon).
  - Order lifelines cleanly so creation/call arrows cross as few inactive lifelines as possible.
- **Strict Message & Return Rules**:
  1. **Golden Return Rule**: *Every request message sent to another lifeline MUST have a corresponding return message (`< - - -`) returning the result/status back before control finishes.*
  2. **Arrow Notation**:
     - **Synchronous call**: Solid line + **solid filled** arrowhead (`───▶`).
     - **Asynchronous call**: Solid line + **stick/open** arrowhead (`───>`).
     - **Return message**: **Dashed** line + **stick/open** arrowhead (`< - - -`).
     - **Self-call** (e.g., internal validation): Solid arrow looping back onto a nested activation bar on the same lifeline.
  3. **Hierarchical Numbering**: Number every message sequentially (`1.`, `2.`, `2.1.`, `3.`, `4.`, ..., and inside `alt`/`opt`/`loop` branches use dotted sub-numbers such as `11.1.`, `11.1.1.`, `11.1.2.` vs `11.2.`, `11.2.1.`, `11.2.2.`).
  4. **Activation Bars (Execution Occurrences)**: Draw vertical activation rectangles on lifelines ONLY while the participant is actively executing. An activation bar **must remain active** until its final return arrow is sent—never terminate an activation bar above a return arrow originating from it.
- **Combined Fragments (Frames)**:
  - **`opt [condition]`**: Single-branch conditional (`if` without `else`), e.g., `opt [invalid data]` → display validation error to Actor.
  - **`alt` frame**: Multi-branch conditional (`if / else`), with `[condition 1]` and `[condition 2]` (or `[else]`) **separated by a horizontal dashed line**. Cascade return messages cleanly back through `DAO` → `Controller` → `View` → `Actor` in each branch, making sure success branch displays a success view/message and failure branch displays an error view/message.
  - **`loop [condition]`**: Iteration (`for` / `while`). **Always** write a clear, valid `[condition]` guard next to `loop` (e.g., `[for each row in ResultSet]`).
  - **`ref` frame / Diagram Linking**: If a sequence diagram is too large or reuses another sub-flow, split it using either a `ref` frame naming the target diagram or an arrow pointing to a note box (`"The flow is continued in Diagram 2."`).

#### `d. Database Queries`
- Provide the exact SQL statements (`SELECT`, `INSERT`, `UPDATE`, `DELETE` with real table and column names matching **Part I.2 Database Design** and parameterized placeholders `?` or `:paramName`) executed by the DAO methods in this feature.

---

## 2. Critical Anti-Patterns ("Trường hợp sai") — NEVER Do These

1. **Inconsistent View / Participant Naming (Slide 17 error)**:
   - **Wrong**: Naming a UI lifeline `HomePage` in one diagram while using `RegisterView`, `BookManagementView`, `AccountManagementView` elsewhere, or failing to follow the defined naming convention.
   - **Right**: Follow a single consistent naming convention for all UI boundaries across the entire SDS (e.g., `<Feature>View`, such as `HomeView`, `RegisterView`, `LoginView`, or the project's declared convention in Section I.1).
2. **Missing `[condition]` Guard on `loop` / `opt` / `alt` Frames (Slide 18 error)**:
   - **Wrong**: Drawing a `loop` frame with no `[condition]` next to the `loop` pentagon, or using double brackets `[[...]]`, or describing batch conversion ("Converts entities to DTO list") inside a per-item loop.
   - **Right**: Every `loop`, `opt`, and `alt` operand MUST have an explicit single-bracket guard `[condition]` (e.g., `loop [for each record in ResultSet]`), and messages inside the loop must represent **one iteration** (creating/adding one DTO item).
3. **Invalid `loop` on Single-Object Lookup or Nonsensical Loop Condition (Slide 19 error)**:
   - **Wrong**: Putting `loop [instance is not null]` around `Init account instance` when querying a **single** record by unique key/username (`findByUsername`), or returning `Return list` for a single-record lookup.
   - **Right**:
     - Single-record lookup (by PK / unique username / ID): **NO `loop`**! Use `alt` (`[record is null]` → return `null` / show not-found message vs `[record is not null]` → instantiate 1 DTO once and return that single DTO).
     - Multi-record search/list query: Use `loop [for each row in ResultSet]` (or `[while rs.next()]`) to instantiate each DTO and add to list, then return the list **after** the `loop` frame closes while the DAO activation bar is still active.
4. **Mismatched / Inverted Messages & Broken Activation Bars**:
   - Never swap success and failure messages inside `alt` branches (e.g., showing "successfully" inside `[unsuccessfully]`), never copy-paste unrelated messages from another feature (e.g., "not found account to delete" in a search scenario), and never send a message or return arrow from a lifeline after its activation bar has already ended.
