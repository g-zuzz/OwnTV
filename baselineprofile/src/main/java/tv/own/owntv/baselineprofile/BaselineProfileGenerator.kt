package tv.own.owntv.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records the OwnTV baseline profile.
 *
 * Everything this journey touches gets AOT-compiled into the shipped APK, so on the low-end ARM
 * boxes OwnTV targets the Compose runtime, Room's query machinery, Koin's graph resolution and the
 * shell composition no longer run interpreted while the user waits for the first screen.
 *
 * **Must be recorded on an API 33+ device** — below that the benchmark library refuses to collect
 * without root, and the arm TV boxes this app targets are typically API 31/32. In practice that
 * means an Android TV **emulator** (API 33+, x86_64 image), with exactly one device attached:
 *
 * ```powershell
 * ./gradlew :app:generateBaselineProfile
 * ```
 *
 * There is no per-variant `generate<Flavor>ReleaseBaselineProfile` task here — `mergeIntoMain = true`
 * collapses them into that one. It records against :app's **x86_64** flavor, which this module pins
 * with `missingDimensionStrategy("abi", "x86_64")`: the arm `standard` APK cannot install on an
 * x86_64 emulator, and the emulator is the only place recording can happen.
 *
 * `mergeIntoMain = true` in `app/build.gradle.kts` puts the result in
 * `app/src/main/generated/baselineProfiles/` so the emulator-recorded profile also ships in the
 * `standard` (arm) APK — the profile is a list of code paths, not machine code, so this is correct. **Regenerate it whenever the startup path changes materially** —
 * a stale profile silently stops helping, it does not fail the build.
 *
 * The journey is deliberately input-driven (D-pad only, no text/resource matching) so it records
 * the same code paths on any box regardless of which playlist, catalog or language is installed,
 * and cannot fail on a device whose catalog is empty.
 *
 * It walks the Stage rail from the top and opens every section with OK — the rail only switches
 * section on OK, and ▶ alone goes back into the section already open, so a walk of ▼ and ▶ records
 * Home over and over. It therefore expects the rail as a default install shows it: start-up on Home
 * and no section hidden (Search, Home, Live TV, Sports, Guide, Movies, Series, Downloads, More).
 * It ends in the full-screen Live TV player, the one place it leaves with Back.
 *
 * **The emulator must already be set up and carry a catalog before recording.** A fresh install
 * opens the setup wizard, and a blind D-pad walk never escapes it — the profile then records the
 * wizard instead of the app, which is exactly what happened to the first recorded profile (555
 * entries for settings, 79 for setup, *one* each for home/movies/series/live/search). So: install
 * `:app:assembleX86_64BenchmarkRelease` by hand, complete the wizard, import a playlist, and only
 * then run the Gradle task — it reinstalls the same APK with `install -r`, which keeps that data.
 * A synthetic M3U served over `http://10.0.2.2:<port>/` from the host is enough and needs no real
 * credentials.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    /**
     * Start-up and Home, which also make the startup profile — the subset ART compiles before the
     * first frame. Kept apart from [journey] so the rest of the app does not swell that subset.
     */
    @Test
    fun startup() = rule.collect(
        packageName = PACKAGE,
        includeInStartupProfile = true,
    ) {
        pressHome()
        startActivityAndWait()
        device.waitForIdle()
        settle()

        // Home, with its rows actually scrolled: the carousel, the row headers and the poster items
        // are the first real composition the user ever waits for.
        browseContentArea()
    }

    /** Every section of the rail, then the full-screen Live TV player. */
    @Test
    fun journey() = rule.collect(packageName = PACKAGE) {
        pressHome()
        startActivityAndWait()
        device.waitForIdle()
        settle()

        // Start-up leaves focus on Home's rail item: up to Search, the top of the rail, then every item
        // in turn — ▼ to it, OK to open it, into its content and back out to the rail. Entering the
        // content is what matters: a section whose grid never composes contributes nothing but its
        // empty scaffold, which is how an earlier profile ended up with a single entry per screen.
        device.pressDPadUp()
        settle()
        repeat(RAIL_ITEMS) { item ->
            if (item > 0) {
                device.pressDPadDown()
                settle()
            }
            device.pressDPadCenter()
            settle()
            when (item) {
                LIVE_TV -> browseLiveList()
                GUIDE -> browseGuide()
                else -> browseContentArea()
            }
        }

        // Last, because Back is the only way out of the player: back up the rail to Live TV, then a
        // channel full screen, CH+/CH−, the channel list over the picture and the controls.
        repeat(RAIL_ITEMS - 1 - LIVE_TV) {
            device.pressDPadUp()
            device.waitForIdle()
        }
        device.pressDPadCenter()
        settle()
        watchLiveChannel()
    }

    /**
     * From the nav rail: step into the section's content, scroll it in both axes, and step back out.
     * Returning is done with LEFT rather than BACK, because BACK on the rail opens the exit dialog. In
     * the film and series grids LEFT from the first column opens the category sheet and the next one
     * leaves it for the rail, hence the presses to spare; extra presses on the rail do nothing.
     */
    private fun androidx.benchmark.macro.MacrobenchmarkScope.browseContentArea() {
        device.pressDPadRight()
        settle()
        repeat(SCROLL_STEPS) {
            device.pressDPadRight()
            device.waitForIdle()
        }
        repeat(SCROLL_STEPS) {
            device.pressDPadDown()
            device.waitForIdle()
        }
        settle()
        backToRail()
    }

    /**
     * Live TV's channel list: ▶ on a row opens its Program details page, so only ▶ into the list, then
     * ▼ through the rows (the preview pane follows), ◀ for the category sheet and ◀ again to the rail.
     */
    private fun androidx.benchmark.macro.MacrobenchmarkScope.browseLiveList() {
        device.pressDPadRight()
        settle()
        repeat(SCROLL_STEPS) {
            device.pressDPadDown()
            device.waitForIdle()
        }
        // Long enough for the preview of the row the list stopped on to start.
        Thread.sleep(OPEN_SETTLE_MS)
        backToRail()
    }

    /**
     * The TV Guide: ▼ through the rows, ▶ into a row's programmes and along them, then BACK — the only
     * way out of a row's programmes, where ◀ moves back along them — and ◀ out to the rail.
     */
    private fun androidx.benchmark.macro.MacrobenchmarkScope.browseGuide() {
        device.pressDPadRight()
        settle()
        repeat(SCROLL_STEPS) {
            device.pressDPadDown()
            device.waitForIdle()
        }
        repeat(SCROLL_STEPS) {
            device.pressDPadRight()
            device.waitForIdle()
        }
        settle()
        device.pressBack()
        settle()
        backToRail()
    }

    /**
     * From Live TV's rail item: a channel full screen, a zap each way, the channel list over the
     * picture, the player controls, and back out of the player.
     */
    private fun androidx.benchmark.macro.MacrobenchmarkScope.watchLiveChannel() {
        device.pressDPadRight()
        settle()
        // ▼ first: whatever the list entered on, a row is focused before OK.
        repeat(2) {
            device.pressDPadDown()
            device.waitForIdle()
        }
        device.pressDPadCenter()
        Thread.sleep(OPEN_SETTLE_MS)
        device.pressKeyCode(android.view.KeyEvent.KEYCODE_CHANNEL_UP)
        Thread.sleep(OPEN_SETTLE_MS)
        device.pressKeyCode(android.view.KeyEvent.KEYCODE_CHANNEL_DOWN)
        Thread.sleep(OPEN_SETTLE_MS)
        // ◀ with the controls hidden: the channel list over the picture; BACK closes it.
        device.pressDPadLeft()
        settle()
        repeat(SCROLL_STEPS) {
            device.pressDPadDown()
            device.waitForIdle()
        }
        device.pressBack()
        settle()
        // OK shows the controls; BACK hides them and BACK again leaves the player.
        device.pressDPadCenter()
        settle()
        device.pressBack()
        settle()
        device.pressBack()
        settle()
    }

    /** ◀ until focus is back on the rail, with presses to spare for a category sheet on the way. */
    private fun androidx.benchmark.macro.MacrobenchmarkScope.backToRail() {
        repeat(SCROLL_STEPS + 4) {
            device.pressDPadLeft()
            device.waitForIdle()
        }
        settle()
    }

    /** Give Compose a beat to actually run the frames we want recorded. */
    private fun androidx.benchmark.macro.MacrobenchmarkScope.settle() {
        device.waitForIdle()
        Thread.sleep(SETTLE_MS)
    }

    private companion object {
        const val PACKAGE = "tv.own.owntv"

        /** The Stage rail's items with every section shown: Search, Home, Live TV, Sports, Guide,
         *  Movies, Series, Downloads and More. */
        const val RAIL_ITEMS = 9

        /** Positions on that rail, from the top, of the sections browsed their own way. */
        const val LIVE_TV = 2
        const val GUIDE = 4
        const val SCROLL_STEPS = 8
        const val SETTLE_MS = 350L
        const val OPEN_SETTLE_MS = 2_500L
    }
}
