# UI/UX DESIGN SYSTEM — NAMBA VEEDU

## 1. Brand & Lifestyle Direction

**NAMBA VEEDU** is designed with a **youthful, energetic, bachelor-squad aesthetic** inspired by modern fintech, gaming squad interfaces, and social apps. It explicitly avoids corporate ERP tables, sterile banking forms, or default Material 3 sample templates.

- **Default Theme:** Dark Mode (Bachelor Lifestyle Dark).
- **Theme Support:** Dark Mode (default) + Light Mode + System.
- **Playful Copy (Configurable):** *"Hey, Bro!"*, *"Welcome to your Veedu"*, *"What's cooking tonight?"*, *"Squad at home"*, *"Time to settle up!"*, *"Fridge running empty?"*, *"Who's on cleaning duty?"*, *"Enna macha, enna help venum?"*. Financial confirmations, security prompts, and errors always use crisp, professional wording.

---

## 2. Color Tokens

### Dark Theme (Default)
| Token | Hex | Usage |
| :--- | :--- | :--- |
| `BackgroundPrimary` | `#121212` | App canvas |
| `BackgroundSecondary` | `#18181B` | Bottom sheets, nav bar, secondary surfaces |
| `CardSurface` | `#1E1E24` | Elevated rounded cards |
| `AccentPrimary` | `#C6F135` | Primary CTA, active tab, key highlights (Electric Lime) |
| `AccentSecondary` | `#FF9F43` | Secondary badges, cooking/warm alerts (Warm Amber) |
| `TextPrimary` | `#F5F5F5` | Headings, primary values |
| `TextSecondary` | `#A1A1AA` | Subtitles, metadata |
| `Success` | `#22C55E` | Receivable, paid, completed |
| `Warning` | `#F59E0B` | Low stock, pending cutoff |
| `Error` | `#EF4444` | Payable, overdue, validation error |
| `BorderSubtle` | `#35353B` | Card outlines, dividers |

### Light Theme
| Token | Hex | Usage |
| :--- | :--- | :--- |
| `BackgroundPrimary` | `#F7F8F2` | Warm off-white canvas |
| `CardSurface` | `#FFFFFF` | Elevated cards |
| `AccentPrimary` | `#557A00` | Accessible deep olive-lime CTA |
| `AccentSecondary` | `#E67E22` | Secondary warm orange |
| `TextPrimary` | `#171717` | Primary text |
| `TextSecondary` | `#71717A` | Secondary text |

---

## 3. Typography

- **Headings / Display / Numbers:** `Poppins` (Bold / SemiBold) — expressive titles and scannable rupee amounts.
- **Body / UI Labels:** `Inter` (Regular / Medium / SemiBold).
- **Tamil Script Fallback:** `Noto Sans Tamil` bundled for crisp Tamil & Tanglish rendering.

---

## 4. Core Components & Motion

- **Cards:** `16dp–20dp` corner radius, `1dp` `BorderSubtle` stroke in dark mode, subtle elevation in light mode.
- **Bottom Navigation:** 5 destinations (`Veedu`, `Money`, `AI`, `Squad`, `Me`) with pill indicator in `AccentPrimary`.
- **Signature Widgets:** Squad Avatar Stack (showing who's at home), Animated Monthly Spend Ring/Bar, Quick Action Grid, Skeleton Shimmer loaders, Custom Empty-State illustrations, Bottom Sheets for quick expense/attendance entry, Pull-to-Refresh, Subtle Haptic Feedback on confirmations.
- **Accessibility:** >= 48dp touch targets, WCAG AA contrast, edge-to-edge system bars, and full respect for `Settings.Global.ANIMATOR_DURATION_SCALE` (reduced motion).
