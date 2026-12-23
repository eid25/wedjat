package com.eid.wedjat.screenshots

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The 1080x2400 panel: what most modern phones report. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w432dp-h960dp-400dpi")
class Shots1080x2400 : ChromeShotCase() {
    override val profile = DeviceProfile.PHONE_1080x2400
}

/** The shorter 1080x2340 panel. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w432dp-h936dp-400dpi")
class Shots1080x2340 : ChromeShotCase() {
    override val profile = DeviceProfile.PHONE_1080x2340
}

/** 1080x2400 with a cutout in the middle of the status bar. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w432dp-h960dp-400dpi")
class Shots1080x2400Notch : ChromeShotCase() {
    override val profile = DeviceProfile.PHONE_1080x2400_NOTCH
}
