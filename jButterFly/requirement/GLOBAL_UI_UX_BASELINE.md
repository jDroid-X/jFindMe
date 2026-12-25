# jFindMe Global UI/UX Aesthetic Baseline & SSOT Contract

Every new or refactored screen in `:jButterFly` MUST extend `BaseActivityJava` and inherit its visual structure exclusively through `UiArchitect` and `ThemeManager` (zero inline/hardcoded styling).

## 1. Header Baseline
- **Factory:** `UiArchitect.createStandardScreenHeader(activity, title, subtitle, backListener)` (or `applyGlobalHeaderGeometry(header)` + `UiArchitect.createBackTriangleButton(...)` for custom right-action headers).
- **Back Navigation Icon:** Always `UiArchitect.createBackTriangleButton(activity, listener, "Back")` (`R.drawable.ic_back_triangle_3d` — 3D left-pointing orange triangle with red boundary & bevel shadow, `clearColorFilter()`, size `ICON_SMALL`), preserving all existing backstack/drawer dispatch logic. Never tint monochrome with `setColorFilter`.
- **Single Help (`?`) Control:** Provided once per sub-screen automatically by `BaseActivityJava.reInjectHelpIcon(...)` using `R.drawable.ic_help_3d` inside `UiArchitect.create3DMedallionBackground(activity)` sized `ICON_SMALL`. Screens MUST NOT add a second `?` icon inside headers or inline search bars. Every screen MUST register an up-to-date entry in `UiArchitect.getScreenHelpContent(context, screenClass)`.

## 2. Unified Stagewise Icon Sizing (`UiArchitect.getResponsiveIconSize`)
- `ICON_TINY`: inline search/clear icons, dialog list item icons, badge chevrons, tile indicators, bottom nav glyphs.
- `ICON_SMALL`: header back triangles, single 3D `?` help medallion, header toolbar actions (Sync, Settings, Add, Export, Clear), map controls.
- `ICON_STANDARD`: settings screen cards, dashboard grid tiles, list row leading icons.
- `ICON_LARGE`: hero banners, empty states, emergency alert medallions.
- `AVATAR_STANDARD`: `getUniversalAvatarSize(context)` (~44dp) for user portraits.

## 3. Unified Borders, Padding, Margins & High-Contrast Typography
- **Borders:** `UiArchitect.getUnifiedBorderWidth(context)` / `getSubtleBorderWidth(context)` / `applyUnifiedCardStroke(...)` honoring `borders_enabled` and `UiScalingMatrixTable.scaleBorderStroke(stage)`.
- **Padding & Margins:** `UiArchitect.getScreenPaddingPx(context)` (16 base), `getCardPaddingPx(context)` (14 base), `getSectionGapPx(context)` (12 base).
- **Typography & Contrast:** Always use `UiArchitect.applyText(context, tv, tier)` / `getResponsiveTextSize(context, tier)` (`TEXT_HEADER`, `TEXT_TITLE`, `TEXT_LABEL`, `TEXT_BODY`, `TEXT_SUB`, `TEXT_MINI`, `BUTTON_TEXT`). Never hardcode `Color.WHITE` / `#0F172A` / fixed text colors against themed containers; always resolve via `getTextColor()`, `getSecondaryTextColor()`, `getGradientOverlayText()`, or `ThemeManager.getContrastTextColor(surface)` / `UiArchitect.applyHighContrastText(...)`.
