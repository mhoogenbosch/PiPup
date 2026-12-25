package nl.rogro82.pipup

import android.content.pm.ServiceInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/// #114: the microphone type is added on Android 11+ only, next to specialUse on 14+.
class MicForegroundTest {
    private val special = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
    private val mic = ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE

    @Test fun neededFromAndroid11() {
        assertFalse(MicForeground.needed(29))
        assertTrue(MicForeground.needed(30))
        assertTrue(MicForeground.needed(35))
    }

    @Test fun withoutMicrophoneTheTypeStaysAsBefore() {
        assertEquals(0, MicForeground.serviceType(29, false))
        assertEquals(0, MicForeground.serviceType(30, false))
        assertEquals(0, MicForeground.serviceType(33, false))
        assertEquals(special, MicForeground.serviceType(34, false))
    }

    @Test fun microphoneIsAddedFromAndroid11() {
        assertEquals(0, MicForeground.serviceType(29, true))
        assertEquals(mic, MicForeground.serviceType(30, true))
        assertEquals(mic, MicForeground.serviceType(33, true))
        assertEquals(special or mic, MicForeground.serviceType(34, true))
    }
}
