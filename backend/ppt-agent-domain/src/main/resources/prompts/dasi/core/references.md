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

- Use the mode, status and `slide_ids` in `run_state` to determine permitted actions. An empty list grants no slide access for editing or rendering. References and past approvals do not expand the current scope.
- Check `project_state` for resource availability, render states and cumulative changes. Slides follow outline order. A null `render_state` means the current render status is unknown.
- `current_plan`: Execution steps and their progress, used to resume unfinished work and track completion.
- `available_skills`: Skill names and descriptions, used to select suited skills to load.
- `active_skills`: Loaded skill instructions, used to apply task-specific methods, workflows, and quality criteria.
- `available_components`: Component names and descriptions, used to select suited components to load.
- `active_components`: Loaded component HTML, used to adapt structure, styling, and behavior to the slide.

## User's Material

- Interpret the original `user_instruction` and accepted `user_addition` messages using `compact_summary` and `conversation_history`. Apply later corrections to earlier requests.
- Follow each `runtime_instruction` from the execution loop within the current mode and authorization.
- Match explicit `skill_id`, `component_id` and `slide_id` references to the supplied catalogs and project state.
- `attachment`: Images attached directly to user messages with their original filenames, used to extract content and guide slide design.
- `annotation`: Comments on selected elements or regions with location and captured slide content, used to locate edit targets and interpret requested changes.
