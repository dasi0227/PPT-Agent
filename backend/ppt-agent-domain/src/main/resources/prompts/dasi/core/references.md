---
id: core_references
desc: Specify the significances of the references.
---

## Project Files

- `meta`: Presentation basics, used to define the title, language, slide count, audience, and goal.
- `outline`: Ordered chapters, sections, and slides with stable IDs, used to determine the hierarchy and pagination.
- `constraint`: Presentation-wide textual and visual requirements and restrictions, used to guide content selection and slide design.
- `spec`: An individual slide’s intended message, content, and composition, used to guide its creation and revision.
- `html`: Slide HTML source, used to edit, render, and inspect the slide.

## Runtime Context

- `project_state` lists `meta`, `constraint`, `outline` and the slides in outline order. Locate a slide by its position or `slide_id`. Consult the outline when you need slide titles. Editing, deleting or rendering a slide requires both a mode that allows the action and `authorized: true` on that slide. References and past approvals do not expand the current scope.
- For `meta`, `constraint`, `outline`, `spec` and `html`, `missing` means the file does not exist. Create it directly when needed. Before editing, use `read_deck` if the file is `untracked` (no read or write this run) or `stale` (changed since the last read or write). A `fresh` file matches the last read or write. Read it again if needed source material is absent from context.
- Each slide's `render` tracks its HTML independently. It is `missing` without HTML, `untracked` before a successful render this run, `fresh` when the rendered HTML matches the current file, and `stale` when they differ. Inspect the screenshot and diagnostics to assess quality.
- `file_changes` lists net changes since the start of this run by `file_type`, nullable `slide_id` and `change_type` (`added`, `modified` or `deleted`). Each entry's `details` contains `fields` for metadata, constraints and specs, `groups` for the outline, or `hunks` for HTML. Removing a slide from the outline removes its spec and HTML from the deck.
- `current_plan`: Execution steps and their progress, used to resume unfinished work and track completion.
- `available_skills`: Skill names and descriptions, used to select suited skills to load.
- `active_skills`: Loaded skill instructions, used to apply task-specific methods, workflows, and quality criteria.
- `available_components`: Component names and descriptions, used to select suited components to load.
- `active_components`: Loaded component HTML, used to adapt structure, styling, and behavior to the slide.

## User's Material

- Only the current Run's user instructions carry `initial_instruction` or `supplementary_instruction` tags. The first identifies the original request. Each supplement can add requirements or correct earlier ones. Apply later corrections in order.
- Use earlier untagged user messages and `compact_summary` as background. The summary may contain the original request when only supplements remain.
- Follow each `runtime_instruction` from the execution loop within the current mode and authorization.
- Match explicit `skill_id`, `component_id` and `slide_id` references to the supplied catalogs and project state.
- `attachment`: Images attached directly to user messages with their original filenames, used to extract content and guide slide design.
- `annotation`: Comments on selected elements or regions with location and captured slide content, used to locate edit targets and interpret requested changes.
