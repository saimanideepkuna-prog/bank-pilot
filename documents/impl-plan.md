# Implementation Plan: HTML Walkthrough Template

## Overview
Create a reusable HTML walkthrough template based on the structure of `docs/loan-application.html`. This template will demonstrate how to create interactive screen mockups with navigation, API documentation, and responsive design. The template includes placeholder example screens that can be easily customized for different workflows.

This is a **documentation-only task** - no application code or tests are involved.

---

## Task Table

| ID | Title | Area | Priority | Depends On | Status |
|----|-------|------|----------|------------|--------|
| T-01 | Create base HTML structure with doctype, meta tags, and embedded styles | docs | High | - | Ready |
| T-02 | Add CSS styling system (custom properties, component styles, responsive design) | docs | High | T-01 | Blocked (waiting on T-01) |
| T-03 | Create TOC sidebar structure and main content area layout | docs | High | T-01, T-02 | Blocked (waiting on T-01, T-02) |
| T-04 | Add 6-8 placeholder example screens demonstrating different screen types | docs | High | T-01, T-02, T-03 | Blocked (waiting on T-01, T-02, T-03) |
| T-05 | Implement JavaScript screen-switching navigation system | docs | High | T-03, T-04 | Blocked (waiting on T-03, T-04) |
| T-06 | Add TOC navigation with active state highlighting | docs | Medium | T-05 | Blocked (waiting on T-05) |
| T-07 | Add documentation comments explaining customization | docs | High | T-04, T-05 | Blocked (waiting on T-04, T-05) |
| T-08 | Add API documentation format examples with comments | docs | Medium | T-04, T-07 | Blocked (waiting on T-04, T-07) |
| T-09 | Add navigation controls (Previous/Next buttons, keyboard support) | docs | Medium | T-05, T-06 | Blocked (waiting on T-05, T-06) |
| T-10 | Verify responsive design and mobile layout | docs | High | T-02, T-03, T-04 | Blocked (waiting on T-02, T-03, T-04) |

---

## Dependency Notes

### Why T-02 depends on T-01
CSS styles must be embedded in a valid HTML structure created in T-01. The style block goes in the `<head>` section.

### Why T-03 depends on T-01 and T-02
The layout structure (grid-based shell with sidebar and main content) requires both the base HTML structure (T-01) and the CSS styling system (T-02) to be in place.

### Why T-04 depends on T-01, T-02, and T-03
Example screens are HTML sections that use the CSS classes (T-02) and are placed within the layout structure (T-03).

### Why T-05 depends on T-03 and T-04
JavaScript navigation logic requires both the layout structure (T-03) to exist and the example screens (T-04) to switch between.

### Why T-06 depends on T-05
TOC navigation with active state highlighting builds on the core screen-switching logic from T-05.

### Why T-07 depends on T-04 and T-05
Documentation comments explaining how to add/customize screens require the example screens (T-04) and navigation system (T-05) to be complete so the comments can reference them.

### Why T-08 depends on T-04 and T-07
API documentation examples should be added to the example screens (T-04) and explained in the documentation comments (T-07).

### Why T-09 depends on T-05 and T-06
Navigation controls (buttons and keyboard) build on the core navigation system (T-05) and TOC navigation (T-06).

### Why T-10 depends on T-02, T-03, and T-04
Responsive design verification requires the CSS (T-02), layout (T-03), and example screens (T-04) to be complete so the mobile layout can be tested.

---

## Blocked Tasks

**None.** This is a standalone documentation task with no dependencies on backend or frontend implementation.

---

## Implementation Details by Task

### T-01: Create base HTML structure with doctype, meta tags, and embedded styles
**File**: `docs/application-walkthrough-template.html`
- Add HTML5 doctype and lang attribute (FR-1)
- Add meta charset UTF-8 and viewport meta tag for mobile responsiveness (NFR-2, AC-6)
- Create title tag with template placeholder
- Add empty `<style>` block in `<head>` for CSS (to be filled in T-02)
- Create basic `<body>` structure with shell div
- Add HTML comment at top explaining this is a template

### T-02: Add CSS styling system (custom properties, component styles, responsive design)
**File**: `docs/application-walkthrough-template.html` (style block)
- Copy CSS custom properties from loan-application.html (:root with color variables) (FR-4, AC-2)
- Add layout styles (grid shell, sidebar, main content area) (FR-1, FR-4)
- Add component styles (cards, buttons, forms, alerts, badges, lists) (FR-4, AC-2)
- Add responsive media queries for mobile devices (NFR-2, AC-6)
- Add comments in CSS explaining key style classes and how to customize colors

### T-03: Create TOC sidebar structure and main content area layout
**File**: `docs/application-walkthrough-template.html`
- Create aside.toc with template title and description (FR-1, AC-2)
- Add empty div#toc for JavaScript-generated navigation (FR-3)
- Create div.main with topbar for screen title and counter (FR-1)
- Add div.layout with app container and note sidebar (FR-1, AC-2)
- Add site header and footer in app container (FR-1, AC-2)

### T-04: Add 6-8 placeholder example screens demonstrating different screen types
**File**: `docs/application-walkthrough-template.html`
- Add example form screen (login/signup style) (FR-2, AC-3)
- Add example list screen (showing data in a list format) (FR-2, AC-3)
- Add example detail screen (showing detailed information) (FR-2, AC-3)
- Add example multi-step form screen (with stepper) (FR-2, AC-3)
- Add example confirmation/success screen (FR-2, AC-3)
- Add example error screen (validation or API error) (FR-2, AC-3)
- Add 1-2 additional placeholder screens as needed (FR-2, AC-3)
- Each screen is a `<section class="screen" data-id="...">` element
- Add HTML comments explaining screen structure and how to add new screens (FR-5, AC-5)

### T-05: Implement JavaScript screen-switching navigation system
**File**: `docs/application-walkthrough-template.html` (script block)
- Create SCREENS array defining all screens with metadata (FR-3, AC-4)
- Implement show(index) function to display selected screen (FR-3, AC-4)
- Hide inactive screens, show active screen (FR-3, AC-4)
- Update screen title and counter in topbar (FR-3)
- Add JavaScript comments explaining how the navigation system works (FR-5, AC-5)

### T-06: Add TOC navigation with active state highlighting
**File**: `docs/application-walkthrough-template.html` (script block)
- Create buildToc() function to generate sidebar navigation from SCREENS array (FR-3, AC-4)
- Add click handlers to TOC buttons (FR-3, AC-4)
- Implement active state highlighting for current screen (FR-3, AC-4)
- Add comments explaining how to group screens in TOC (FR-5, AC-5)

### T-07: Add documentation comments explaining customization
**File**: `docs/application-walkthrough-template.html`
- Add HTML comment block at top explaining template purpose and usage (FR-5, AC-5)
- Add comments in HTML explaining how to add new screens (FR-5, AC-5)
- Add comments explaining how to customize screen content (FR-5, AC-5)
- Add comments explaining how to update SCREENS array (FR-5, AC-5)
- Add comments explaining how to modify styles and colors (FR-5, AC-5)
- Add comments in JavaScript explaining navigation customization (FR-5, AC-5)

### T-08: Add API documentation format examples with comments
**File**: `docs/application-walkthrough-template.html`
- Add example API documentation to note sidebar for selected screens (FR-6, AC-2)
- Show format: HTTP method, endpoint, parameters, response (FR-6)
- Use `<code class="api">` styling from loan-application.html (FR-6, AC-2)
- Add comments explaining how to document API calls (FR-5, FR-6, AC-5)
- Include examples of different API patterns (GET, POST, error responses)

### T-09: Add navigation controls (Previous/Next buttons, keyboard support)
**File**: `docs/application-walkthrough-template.html`
- Create bottom navigation bar with Previous/Next buttons (FR-3, AC-4)
- Implement button click handlers calling show(index ± 1) (FR-3, AC-4)
- Add keyboard event listener for arrow keys (FR-3, AC-4)
- Disable Previous on first screen, Next on last screen (FR-3, AC-4)
- Add hint text between navigation buttons (FR-3)
- Add comments explaining navigation controls (FR-5, AC-5)

### T-10: Verify responsive design and mobile layout
**File**: `docs/application-walkthrough-template.html` (manual verification)
- Open template in browser and test desktop layout (NFR-2, AC-6)
- Test mobile layout using browser developer tools (NFR-2, AC-6)
- Verify sidebar collapses appropriately on mobile (NFR-2, AC-6)
- Verify navigation bar adjusts on mobile (NFR-2, AC-6)
- Verify all example screens are readable on mobile (NFR-2, AC-6)
- Adjust CSS media queries if needed (NFR-2, AC-6)

---

## Acceptance Criteria Mapping

- **AC-1**: HTML file created in docs/ directory as `application-walkthrough-template.html` → T-01
- **AC-2**: Follows same structure and styling as loan-application.html → T-01, T-02, T-03, T-08
- **AC-3**: Contains 6-8 example placeholder screens demonstrating different screen types → T-04
- **AC-4**: Navigation between screens works smoothly → T-05, T-06, T-09
- **AC-5**: Includes HTML comments with instructions for customization → T-07, T-08
- **AC-6**: Mobile-responsive design implemented → T-02, T-10

---

## Notes

- **No tests required**: This is a documentation file, not application code (per requirements brief)
- **Single self-contained file**: All CSS and JavaScript are inline (NFR-4, AC-1)
- **Template approach**: Since specific screens aren't defined, example/placeholder screens demonstrate different patterns that can be customized
- **File location**: `docs/application-walkthrough-template.html` as suggested in AC-1
- **Base reference**: Structure and styles copied from `docs/loan-application.html` (FR-1, FR-4, NFR-3, AC-2)
- **Maintainability**: Extensive comments make it easy for others to customize (NFR-1, AC-5)
- **Consistency**: Uses identical CSS patterns and structure from loan-application.html (NFR-3, AC-2)

---

## Suggested Example Screens (T-04)

1. **Login Form Screen**: Demonstrates simple form with username/password fields
2. **Multi-field Form Screen**: Demonstrates complex form with multiple input types (text, select, radio, textarea)
3. **List/Table Screen**: Demonstrates displaying data in list format with badges/status
4. **Detail View Screen**: Demonstrates detailed information display with definition list
5. **Stepper Form Screen**: Demonstrates multi-step process with stepper component
6. **Confirmation/Success Screen**: Demonstrates success message with summary
7. **Error Screen**: Demonstrates validation errors and API error handling
8. **Dashboard/Home Screen**: Demonstrates landing page with cards and actions

Each screen should have:
- Descriptive data-id attribute
- Example content showing common UI patterns
- Comments explaining what it demonstrates
- Entry in SCREENS array with title, description, and optional API documentation
