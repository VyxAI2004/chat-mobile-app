package vn.edu.course.chat.ui.call;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CallLogFormatterTest {
    @Test
    public void encodesAndParsesMissedAndCompletedCalls() {
        String missed = CallLogFormatter.encodeMissed();
        assertTrue(CallLogFormatter.isCallLog(missed));
        assertTrue(CallLogFormatter.isMissedCall(missed));
        assertEquals(-1L, CallLogFormatter.parseCompletedDurationSeconds(missed));

        String completed = CallLogFormatter.encodeCompleted(84L);
        assertTrue(CallLogFormatter.isCallLog(completed));
        assertFalse(CallLogFormatter.isMissedCall(completed));
        assertEquals(84L, CallLogFormatter.parseCompletedDurationSeconds(completed));
        assertEquals("01:24", CallLogFormatter.formatDuration(84L));

        assertFalse(CallLogFormatter.isCallLog("Hello world"));
        assertEquals(-1L, CallLogFormatter.parseCompletedDurationSeconds("[CALL:COMPLETED:abc]"));
    }
}
