# LiquidGlass for Jetpack Compose

An Android SDK that brings the iPhone-style "liquid glass" look to Jetpack Compose: a tab bar with a glass lens that refracts, stretches and morphs, plus glass surfaces, buttons and a toggle that blur and bend whatever sits behind them.

- **Version:** 1.0.0
- **Coordinates:** `io.liquidglass:liquidglass:1.0.0`
- **Licence:** [Apache License 2.0](LICENSE)
- **Status:** release candidate. It is verified on an Android 17 (API 37) emulator only. Read [Release readiness](#release-readiness) before shipping it in a production app.

![SDK output next to the reference video](docs/uat/evidence/r3_compare.png)

## Contents

1. [What you get](#what-you-get)
2. [Supported versions](#supported-versions)
3. [Install](#install)
4. [Quick start](#quick-start)
5. [Implementation plan](#implementation-plan)
6. [API reference](#api-reference)
7. [Styling](#styling)
8. [Using it from a Java project](#using-it-from-a-java-project)
9. [Behaviour by Android version](#behaviour-by-android-version)
10. [Accessibility](#accessibility)
11. [Performance](#performance)
12. [Troubleshooting](#troubleshooting)
13. [Build, test and publish](#build-test-and-publish)
14. [Sample app](#sample-app)
15. [Release readiness](#release-readiness)
16. [Project documents](#project-documents)
17. [Licence](#licence)

## What you get

| Component | What it does |
|---|---|
| `LiquidGlassTabBar` | A floating pill tab bar. The selection indicator is a glass lens you can tap or drag. It morphs when pressed, stretches with speed, and pulls the bar's end like rubber when dragged past it. |
| `LiquidGlassSurface` | A glass card or panel over any content. |
| `LiquidGlassButton` | A glass button with a press animation. |
| `LiquidGlassToggle` | A switch with a glass thumb. Tap only; it has no drag gesture yet. |
| `Modifier.liquidBackdrop` and `Modifier.liquidGlass` | The building blocks. Record any content as a backdrop, then draw glass over it in any shape. |

The lens has no painted colour ring. The colour on its rim is the content under it, mirrored by the glass and split into thin rainbow edges, as on iOS.

## Supported versions

### What the SDK is built with

| Item | Version |
|---|---|
| Kotlin | 2.2.20 |
| Java bytecode | 17 (class file version 61) |
| JDK used to build | 21 |
| Android Gradle Plugin | 8.13.0 |
| Gradle | 8.14.4 |
| Compose BOM | 2025.06.01 (Compose UI, Foundation and Animation 1.8.3) |
| `compileSdk` | 36 |
| `minSdk` | 24 (Android 7.0) |

### What your app needs

| Item | Requirement | Notes |
|---|---|---|
| `minSdk` | 24 or higher | Lower values fail the manifest merge. |
| `compileSdk` | 35 or higher | Required by Compose 1.8.3, which the SDK depends on. |
| Kotlin | 2.2.20 recommended | Tested with 2.2.20 only. Kotlin 2.1.x can normally read libraries built with 2.2, but that is untested here. Kotlin 2.0 and older are not supported. |
| Compose compiler | The `org.jetbrains.kotlin.plugin.compose` Gradle plugin at your Kotlin version | From Kotlin 2.0 the Compose compiler ships with Kotlin. |
| Compose | UI 1.8.3 or newer | Gradle upgrades older versions automatically through the SDK's dependencies. |
| Java | Source and target compatibility 17 or higher | Builds were run on JDK 21. |
| Android Gradle Plugin | 8.6 or newer recommended | Tested with 8.13.0 only. AGP 8.6 is the first version that supports `compileSdk` 35. |

### Languages

- **Kotlin:** fully supported. The whole public API is Kotlin and Compose.
- **Java:** the SDK cannot be called directly from Java, because Compose functions are Kotlin-only. A Java app can still use it through one small Kotlin file. See [Using it from a Java project](#using-it-from-a-java-project).

### Tested on

| Device | Android | Result |
|---|---|---|
| Pixel_10a emulator, arm64, software rendering | 17 (API 37) | All screens and rendering modes run with no crashes. |

No physical device and no Android version below 17 has been tested. The fallback rendering for older versions was exercised only by forcing it on API 37.

## Install

### Option A: as a module in the same Gradle build

Copy the `liquidglass` folder into your project, then:

```kotlin
// settings.gradle.kts
include(":liquidglass")
```

```kotlin
// app/build.gradle.kts
dependencies {
    implementation(project(":liquidglass"))
}
```

### Option B: from Maven Local

Publish the library once from this project:

```bash
./gradlew :liquidglass:publishToMavenLocal
```

Then in your app:

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        mavenLocal()
    }
}
```

```kotlin
// app/build.gradle.kts
dependencies {
    implementation("io.liquidglass:liquidglass:1.0.0")
}
```

### Option C: as an AAR file

Build `liquidglass/build/outputs/aar/liquidglass-release.aar` with `./gradlew :liquidglass:assembleRelease`, copy it into `app/libs/`, and add the Compose dependencies yourself, because a bare AAR carries no dependency list:

```kotlin
dependencies {
    implementation(files("libs/liquidglass-release.aar"))
    implementation(platform("androidx.compose:compose-bom:2025.06.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
}
```

The SDK is not published to Maven Central or any remote repository.

### App configuration

Your app module needs Compose turned on:

```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    compileSdk = 36
    defaultConfig { minSdk = 24 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}
```

- **Permissions:** none. The SDK's manifest is empty.
- **R8 and ProGuard:** no rules needed. The SDK uses no reflection.
- **Right-to-left layouts:** add `android:supportsRtl="true"` to your `<application>` tag if your app supports them.

## Quick start

### A tab bar

```kotlin
@Composable
fun BottomBar(tabs: List<LiquidTab>) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    LiquidGlassTabBar(
        items = tabs,
        selectedIndex = selected,
        onSelect = { selected = it },
        modifier = Modifier.width(300.dp),
    )
}
```

`selectedIndex` is the single source of truth. `onSelect` fires once, on tap-up or when a drag is released. If you do not update `selectedIndex`, the lens returns to where it was.

Build the tabs from any `ImageVector` icons:

```kotlin
val tabs = listOf(
    LiquidTab(label = "Home", icon = homeIcon),
    LiquidTab(label = "New", icon = gridIcon),
    LiquidTab(label = "Radio", icon = radioIcon),
    LiquidTab(label = "Library", icon = libraryIcon),
)
```

### Glass over your own content

Glass needs to know what is behind it. Record the content with `liquidBackdrop`, then place glass as a sibling on top.

```kotlin
@Composable
fun Screen(tabs: List<LiquidTab>) {
    val backdrop = rememberLiquidBackdrop()
    var selected by rememberSaveable { mutableIntStateOf(0) }

    Box(Modifier.fillMaxSize()) {
        // 1. The content behind the glass
        LazyColumn(Modifier.fillMaxSize().liquidBackdrop(backdrop)) {
            items(50) { Text("Row $it", Modifier.padding(16.dp)) }
        }

        // 2. Glass, as siblings of that content
        LiquidGlassSurface(
            backdrop = backdrop,
            modifier = Modifier.padding(16.dp).fillMaxWidth().height(120.dp),
        ) {
            Text("Frosted card", Modifier.align(Alignment.Center))
        }

        LiquidGlassTabBar(
            items = tabs,
            selectedIndex = selected,
            onSelect = { selected = it },
            backdrop = backdrop,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
                .width(320.dp),
        )
    }
}
```

### Three layout rules

1. **Glass must be a sibling of the recorded content, never inside it.** Glass inside its own backdrop is skipped and logs one warning in debug builds.
2. **Leave room around the tab bar.** The lens sticks out 7 dp above and below the 68 dp bar, and the bar can stretch up to 30 dp sideways.
3. **Do not clip the tab bar's parent.** Clipping cuts off the lens and the stretch.

## Implementation plan

A step-by-step plan for adding the SDK to an existing app.

### Phase 1: Check prerequisites

- [ ] `minSdk` is 24 or higher and `compileSdk` is 35 or higher.
- [ ] Kotlin is 2.2.20, or you accept testing your own Kotlin 2.1.x build.
- [ ] Compose is enabled in the module that will show the glass.
- [ ] Decide how to consume the SDK: module, Maven Local, or AAR. See [Install](#install).

### Phase 2: Add the dependency and build

- [ ] Add the dependency and sync Gradle.
- [ ] Build a debug APK and confirm there are no duplicate-class or manifest-merge errors.
- [ ] Build a release APK with R8 on and confirm it still runs.

### Phase 3: Integrate the tab bar

- [ ] Hoist the selected tab index into your navigation state. Use `rememberSaveable` or your ViewModel so it survives rotation.
- [ ] Replace your bottom navigation with `LiquidGlassTabBar` (2 to 5 tabs).
- [ ] Connect `onSelect` to your navigation.
- [ ] Apply the [three layout rules](#three-layout-rules).

### Phase 4: Add the backdrop

- [ ] Wrap the screen content in `Modifier.liquidBackdrop(backdrop)`.
- [ ] Pass the same `backdrop` to the tab bar and to any surface, button or toggle.
- [ ] Scroll content behind the bar and confirm it blurs, and that content inside the lens stays sharp.

### Phase 5: Match your brand

- [ ] Set `selectedColor` and the unselected colours.
- [ ] Adjust tint, blur and refraction through `LiquidGlassStyle` if needed. See [Styling](#styling).
- [ ] Check the bar over your lightest and darkest screens.

### Phase 6: Test before release

- [ ] Run on a physical phone with Android 13 or newer. Check that drags and flicks feel smooth.
- [ ] Run on Android 12 and on an Android 8 to 11 device or emulator to check both fallbacks.
- [ ] Turn on TalkBack and move through the tabs.
- [ ] Set the font size to its largest and confirm nothing is cut off.
- [ ] Turn on "Remove animations" and confirm selection still works.
- [ ] Switch to a right-to-left language and confirm taps and drags land on the right tab.
- [ ] Rotate the device and confirm the selected tab is kept.

### Phase 7: Roll out

- [ ] Ship behind a feature flag or to a small percentage of users first.
- [ ] Watch crash reports and slow-frame rates on older and lower-end devices.

## API reference

### `LiquidGlassTabBar`

```kotlin
@Composable
fun LiquidGlassTabBar(
    items: List<LiquidTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: LiquidBackdrop? = null,
    style: LiquidGlassStyle = LiquidGlassDefaults.barStyle(),
    lensStyle: LiquidGlassStyle = LiquidGlassDefaults.lensReleasedStyle(),
    lensPressedStyle: LiquidGlassStyle = LiquidGlassDefaults.lensPressedStyle(),
    selectedColor: Color = LiquidGlassTokens.SelectedTint,
    unselectedIconColor: Color = LiquidGlassTokens.UnselectedIcon,
    unselectedLabelColor: Color = LiquidGlassTokens.UnselectedLabel,
    showLabels: Boolean = true,
    hapticsEnabled: Boolean = true,
)
```

| Parameter | Meaning |
|---|---|
| `items` | 2 to 5 tabs. |
| `selectedIndex` | The selected tab. Out-of-range values are clamped. |
| `onSelect` | Called once per committed change, on tap-up or drag release. Never called during a drag. |
| `backdrop` | The content behind the bar. With `null` the bar shows its tint only; the lens still refracts the icons and labels. |
| `style` | Glass style of the bar. |
| `lensStyle`, `lensPressedStyle` | Lens look when released and while pressed. The bar animates between them. |
| `selectedColor` | Icon and label colour of the selected tab. |
| `showLabels` | Set to `false` for icon-only tabs. Labels also hide on their own at font scale 1.5 and above. |
| `hapticsEnabled` | A light tick as the lens crosses each tab while dragging. |

Size: the bar is 68 dp tall and takes its width from the `modifier`.

A second overload adds `state: LiquidTabBarState` as the last parameter. Use `rememberLiquidTabBarState()` when you need to drive the lens from code, for example in UI tests:

```kotlin
val state = rememberLiquidTabBarState()
LiquidGlassTabBar(items, selected, { selected = it }, state = state)
// state.scriptDown(46.5f); state.scriptMove(-30f); state.scriptUp()
```

Positions are in dp from the bar's physical left edge. Scripted input runs through the same gesture logic as real touches.

### `LiquidTab`

```kotlin
data class LiquidTab(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector? = null,
    val contentDescription: String? = null,
)
```

Icons are drawn in a 28 dp box and tinted by the bar. Labels are 11 sp, semi-bold, one line. `contentDescription` defaults to `label`.

### Backdrop

```kotlin
@Composable fun rememberLiquidBackdrop(): LiquidBackdrop

fun Modifier.liquidBackdrop(backdrop: LiquidBackdrop): Modifier

fun Modifier.liquidGlass(
    backdrop: LiquidBackdrop,
    shape: Shape = CircleShape,
    style: LiquidGlassStyle = LiquidGlassDefaults.surfaceStyle(),
): Modifier
```

- `liquidBackdrop` records the content of the node it is applied to. Recording happens only while at least one glass node uses the backdrop.
- `liquidGlass` draws the part of the backdrop under the node through the glass, clipped to `shape`.
- Several glass nodes can share one backdrop.

### `LiquidGlassSurface`

```kotlin
@Composable
fun LiquidGlassSurface(
    backdrop: LiquidBackdrop,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(LiquidGlassTokens.BarCornerRadius),
    style: LiquidGlassStyle = LiquidGlassDefaults.surfaceStyle(),
    content: @Composable BoxScope.() -> Unit,
)
```

### `LiquidGlassButton`

```kotlin
@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    backdrop: LiquidBackdrop,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    style: LiquidGlassStyle = LiquidGlassDefaults.buttonStyle(),
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit,
)
```

Pressing scales the button to 1.06 and strengthens the glass effect. Disabled buttons are drawn at half opacity. The minimum size is 48×48 dp.

### `LiquidGlassToggle`

```kotlin
@Composable
fun LiquidGlassToggle(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    backdrop: LiquidBackdrop,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    checkedTrackColor: Color = Color(0xFF34C759),
    style: LiquidGlassStyle = LiquidGlassDefaults.toggleStyle(),
)
```

The toggle responds to taps. Dragging the thumb is not implemented.

## Styling

`LiquidGlassStyle` is an immutable value. Copy a default and change what you need:

```kotlin
val darkBar = LiquidGlassDefaults.barStyle().copy(
    tint = Color(0xFF1C1C1E),
    tintAlpha = 0.70f,
    blurRadius = 20.dp,
)
```

| Field | Default (bar) | Range | Meaning |
|---|---|---|---|
| `tint` | `#F7F7F8` | any colour | Colour of the glass. |
| `tintAlpha` | 0.85 | 0 to 1 | How opaque the tint is. |
| `blurRadius` | 12 dp | 0 to 50 dp | Blur of the content behind. |
| `refractionHeight` | 8 dp | 0 and up | Width of the edge band that bends content. |
| `refractionAmount` | 6 dp | 0 and up | How far the edge shifts content. |
| `magnification` | 1.0 | 1.0 to 1.5 | Zoom at the centre. |
| `chromaticAberration` | 0 | 0 to 1 | Strength of the rainbow edges on refracted content. |
| `highlight` | 1 dp rim | n/a | Rim width, opacity, intensity and light angle (`LiquidHighlight`). |
| `shadow` | 10 % black | n/a | Drop shadow (`LiquidShadow`), or `null` for none. |
| `cornerRadius` | unspecified | n/a | Unspecified takes the radius from the shape. |
| `reduceMotion` | `null` | n/a | `null` follows the system "Remove animations" setting. |
| `forceFallback` | `null` | n/a | Testing only. Forces a lower rendering mode: `BlurOnly` or `Solid`. |

Out-of-range and `NaN` values are clamped or replaced by defaults. Nothing throws.

Ready-made styles in `LiquidGlassDefaults`:

| Function | Use |
|---|---|
| `barStyle()`, `surfaceStyle()` | Bars, cards and panels. |
| `lensReleasedStyle()`, `lensPressedStyle()` | The tab bar lens. Sized for a 72 to 82 dp drop; too strong for small controls. |
| `buttonStyle()`, `toggleStyle()` | Small controls, with gentler bending. |

All design constants (sizes, colours, spring values) are public in `LiquidGlassTokens`.

## Using it from a Java project

Compose functions can only be called from Kotlin, so a pure-Java call site is not possible. A Java app can still use the SDK by adding one Kotlin file that wraps the glass in a regular Android `View`.

1. Add the Kotlin and Compose plugins to the module (see [App configuration](#app-configuration)). Kotlin and Java files can live in the same module.
2. Add a Kotlin bridge:

```kotlin
// GlassTabBarView.kt
class GlassTabBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : AbstractComposeView(context, attrs) {

    var tabs: List<LiquidTab> by mutableStateOf(emptyList())
    var selectedIndex: Int by mutableIntStateOf(0)
    var onTabSelected: ((Int) -> Unit)? = null

    init {
        // The lens sticks out of the bar, so this view must not clip it.
        clipChildren = false
        clipToPadding = false
    }

    @Composable
    override fun Content() {
        LiquidGlassTabBar(
            items = tabs,
            selectedIndex = selectedIndex,
            onSelect = { selectedIndex = it; onTabSelected?.invoke(it) },
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 10.dp).fillMaxWidth(),
        )
    }
}
```

3. Use it from Java like any other view:

```java
GlassTabBarView bar = findViewById(R.id.glass_bar);
bar.setTabs(tabs);
bar.setOnTabSelected(index -> {
    showTab(index);
    return kotlin.Unit.INSTANCE;
});
```

Build the `tabs` list in Kotlin as well, because `ImageVector` icons are easiest to create there. Also set `android:clipChildren="false"` on the view's parent layout so the lens is not cut off.

## Behaviour by Android version

| Android | API | What is drawn |
|---|---|---|
| 13 and newer | 33+ | Full effect: blur, edge refraction, magnification and rainbow edges, drawn by a GPU shader. |
| 12 and 12L | 31 to 32 | Blur. The lens magnifies its content and gets two thin coloured strokes in place of real refraction. |
| 7.0 to 11 | 24 to 30 | A solid tint with no blur. The lens magnifies its content. |

Sizes, gestures and animations are the same on every version. Only the glass optics change.

## Accessibility

- **Screen readers:** each tab is exposed as a tab with its label and its selected state. Double-tap selects. The lens itself is not focusable.
- **Keyboard and D-pad:** tabs can be focused and show a 2 dp focus ring. Enter, D-pad centre or Space selects.
- **Large fonts:** labels hide at font scale 1.5 and above, so the bar keeps its height and nothing is cut off.
- **Reduced motion:** with the system "Remove animations" setting on, the lens jumps instead of springing, the rubber-band stretch is capped at 8 dp, and the rainbow edges are turned off. The setting is picked up live.
- **Right-to-left:** lens position, taps, drags and the rubber band are mirrored.

Spoken TalkBack output has not been tested on a device.

## Performance

- The bar redraws only while something moves. At rest it renders zero frames.
- Animation state is read in the draw phase, so dragging the lens does not recompose your screen.
- Paints, gradients and shaders are cached between frames.
- On Android 13 and newer, one shader effect object is created per frame while the lens is animating. That is a platform limit: the effect cannot be changed once created.

Frame rate has not been measured. The only test device was a software-rendered emulator running at about 3 frames per second. Profile on a real phone before release, with blur behind long scrolling lists in particular.

## Troubleshooting

| Symptom | Cause and fix |
|---|---|
| The top and bottom of the lens are cut off | A parent clips its children. Remove `clip`, `clipToBounds` or a clipping `Surface` around the bar, and leave at least 8 dp of space above and below. |
| The bar's end is cut off when dragging past it | The bar stretches up to 30 dp sideways. Leave horizontal room. |
| The bar shows a flat tint with no blur | No `backdrop` was passed, or the device runs Android 11 or older. |
| Glass draws nothing and logcat shows a `LiquidGlass` warning | The glass node is inside the content it records. Make it a sibling. |
| The lens jumps back after a tap | `onSelect` did not update `selectedIndex`. |
| Tabs do not mirror in a right-to-left language | Add `android:supportsRtl="true"` to the manifest. |
| Build fails asking for `compileSdk` 35 | Compose 1.8.3 requires it. Raise `compileSdk`. |
| Build fails with a Kotlin metadata version error | Your Kotlin is too old to read the library. Use Kotlin 2.2.20. |
| The lens rim looks colourless | That is correct over plain content. Rim colour comes only from the icons and labels under the lens. |

## Build, test and publish

Requirements: JDK 17 or newer (JDK 21 was used) and the Android SDK with platform 36.

```bash
./gradlew :liquidglass:assembleRelease
```

```bash
./gradlew :liquidglass:testDebugUnitTest
```

```bash
./gradlew :sample:assembleDebug
```

```bash
./gradlew :liquidglass:publishToMavenLocal
```

- The release AAR is written to `liquidglass/build/outputs/aar/liquidglass-release.aar`.
- There are 34 unit tests. They cover the motion maths: springs, rubber band, flick targeting, right-to-left mapping and value clamping.
- There are no automated UI or screenshot tests.

To publish to a remote Maven repository, add your repository and credentials to the `publishing` block in `liquidglass/build.gradle.kts`. Only Maven Local is configured.

## Sample app

The `:sample` module has two screens:

- **Reference:** the tab bar on a plain background, laid out like the reference video.
- **Showcase:** a glass card, buttons, a toggle and the tab bar over colourful scrolling content.

Install it on a connected device or emulator:

```bash
./gradlew :sample:installDebug
```

Launch a screen directly:

```bash
adb shell am start -n io.liquidglass.sample/.MainActivity --es screen reference
```

```bash
adb shell am start -n io.liquidglass.sample/.MainActivity --es screen showcase
```

Optional launch extras:

| Extra | Effect |
|---|---|
| `--ez replay true` | Loops the reference video's gesture sequence (Reference screen). |
| `--es fallback BlurOnly` or `--es fallback Solid` | Forces the rendering used on older Android versions. |
| `--ez rtl true` | Forces a right-to-left layout. |

## Release readiness

### Verified

- [x] Clean build of the library, the sample and the Maven publication.
- [x] 34 of 34 unit tests pass.
- [x] Runs on an Android 17 (API 37) emulator with no crashes on any screen or rendering mode.
- [x] The tab bar matches the reference video in four states: pressed on the first tab, travelling between tabs, pressed on the last tab, and released.
- [x] QA round 2: 21 of 31 acceptance criteria passed and 7 were partly verified. Two more were closed by later spec rulings, and one (frame rate) could not be tested.

### Not yet verified

- [ ] Smoothness and memory use on a physical phone.
- [ ] Real devices or emulator images for Android 7 to 12.
- [ ] Spoken TalkBack output.
- [ ] Medium-speed flicks, which were unreliable on the test emulator.
- [ ] A full QA pass after the final lens change. That change had a visual check and the unit tests only.
- [ ] Kotlin versions other than 2.2.20 and AGP versions other than 8.13.0.

### Known limitations

- `LiquidGlassToggle` has no drag gesture.
- The lens optics are tuned for light backgrounds. Check dark themes and adjust the styles.
- The SDK is not published to a remote Maven repository.

## Project documents

| Document | Contents |
|---|---|
| [docs/ux/ANIMATION_SPEC.md](docs/ux/ANIMATION_SPEC.md) | Motion measured from the reference video: timeline, springs, stretch, rubber band, optics. |
| [docs/ux/UX_CONTRACT.md](docs/ux/UX_CONTRACT.md) | The API contract and the 31 acceptance criteria. |
| [docs/ux/UX_AMENDMENT_R1.md](docs/ux/UX_AMENDMENT_R1.md) | Spec changes made after each review round. Where it differs from the two documents above, it wins. |
| [docs/ui/IMPLEMENTATION_NOTES.md](docs/ui/IMPLEMENTATION_NOTES.md) | File map and how the SDK is built internally. |
| [docs/qa/QA_REPORT_R1.md](docs/qa/QA_REPORT_R1.md), [docs/qa/QA_REPORT_R2.md](docs/qa/QA_REPORT_R2.md) | Test results and defects for both QA rounds. |
| [docs/dev/DEV_FIX_LOG_R1.md](docs/dev/DEV_FIX_LOG_R1.md) | What was fixed after QA round 1 and how. |
| [docs/uat/UAT_REPORT.md](docs/uat/UAT_REPORT.md) | Final acceptance report. |

## Licence

LiquidGlass is released under the [Apache License 2.0](LICENSE). You may use, modify and distribute it, including in commercial apps, as long as you keep the licence and copyright notices. It comes with no warranty.
