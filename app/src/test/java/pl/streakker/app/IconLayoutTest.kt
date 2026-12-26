package pl.streakker.app

import org.junit.Assert.assertEquals
import org.junit.Test

class IconLayoutTest {
    @Test fun fourSizesFromColorOsAt560dpi() {
        assertEquals(IconLayout.Flame, iconLayout(196/3.5f, 196/3.5f, true))
        assertEquals(IconLayout.Tall, iconLayout(196/3.5f, 514/3.5f, true))
        assertEquals(IconLayout.Wide, iconLayout(514/3.5f, 196/3.5f, true))
        assertEquals(IconLayout.Square, iconLayout(514/3.5f, 514/3.5f, true))
        assertEquals(IconLayout.Flame, iconLayout(210f, 210f, false))
    }

    @Test fun tallLauncher3GridDoesNotConfuseRowsAndColumns() {
        assertEquals(IconLayout.Flame, iconLayout(78f, 136f, true))
        assertEquals(IconLayout.Wide, iconLayout(162f, 136f, true))
        assertEquals(IconLayout.Tall, iconLayout(78f, 270f, true))
        assertEquals(IconLayout.Square, iconLayout(162f, 270f, true))
    }
}
