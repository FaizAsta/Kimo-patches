package app.morphe.extension.instagram.patches.devFlags;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public class MediaQualityFlagsTest {
    // A mobile config id and the index of one of its parameters, as HookFlags reads them.
    private static final Pattern FLAG = Pattern.compile("\\d+::\\d+");

    @Test
    public void everyFlagIsAConfigAndParameterId() {
        for (String flag : MediaQualityFlags.ON) assertTrue(flag, FLAG.matcher(flag).matches());
        for (String flag : MediaQualityFlags.OFF) assertTrue(flag, FLAG.matcher(flag).matches());
        for (String flag : MediaQualityFlags.NUMBERS.keySet()) assertTrue(flag, FLAG.matcher(flag).matches());
    }

    @Test
    public void noFlagIsListedTwiceOrInMoreThanOneGroup() {
        Set<String> seen = new HashSet<>();
        for (String flag : MediaQualityFlags.ON) assertTrue("Listed twice: " + flag, seen.add(flag));
        for (String flag : MediaQualityFlags.OFF) assertTrue("Listed twice or in both groups: " + flag, seen.add(flag));
        for (String flag : MediaQualityFlags.NUMBERS.keySet()) {
            assertTrue("Listed as both a switch and a number: " + flag, seen.add(flag));
        }
    }

    @Test
    public void applyForcesTheFirstGroupOnAndTheSecondOff() {
        Map<String, Boolean> flags = new HashMap<>();
        MediaQualityFlags.apply(flags);

        assertEquals(MediaQualityFlags.ON.length + MediaQualityFlags.OFF.length, flags.size());
        for (String flag : MediaQualityFlags.ON) assertEquals(flag, Boolean.TRUE, flags.get(flag));
        for (String flag : MediaQualityFlags.OFF) assertEquals(flag, Boolean.FALSE, flags.get(flag));
    }

    @Test
    public void applyLeavesOtherFlagsAlone() {
        Map<String, Boolean> flags = new HashMap<>();
        flags.put("81826::0", true);
        flags.put("110800::0", false);
        MediaQualityFlags.apply(flags);

        assertEquals(Boolean.TRUE, flags.get("81826::0"));
        assertEquals(Boolean.FALSE, flags.get("110800::0"));
    }

    @Test
    public void applyNumbersAddsEveryNumber() {
        Map<String, Long> flags = new HashMap<>();
        MediaQualityFlags.applyNumbers(flags);

        assertEquals(MediaQualityFlags.NUMBERS, flags);
    }

    @Test
    public void applyNumbersKeepsAValueTheUserChose() {
        Map<String, Long> flags = new HashMap<>();
        flags.put("55416::1", 80L);
        flags.put("1::1", 7L);
        MediaQualityFlags.applyNumbers(flags);

        assertEquals(Long.valueOf(80), flags.get("55416::1"));
        assertEquals(Long.valueOf(7), flags.get("1::1"));
        assertEquals(Long.valueOf(MediaQualityFlags.BEST_COMPRESSION_QUALITY), flags.get("80122::1"));
    }

    @Test
    public void compressionQualityNeverExceedsTheTopOfItsScale() {
        // Bitmap.compress throws for a quality above 100, so none of the quality numbers may go past it.
        for (Map.Entry<String, Long> number : MediaQualityFlags.NUMBERS.entrySet()) {
            if (number.getValue() == MediaQualityFlags.UNCAPPED_WIDTH) continue;
            assertEquals(number.getKey(), 100L, (long) number.getValue());
        }
    }

    @Test
    public void coversVideoPlaybackPhotoViewingChatsAndUploads() {
        // Playback is no longer limited to the screen width or, in data saver, to the lowest quality.
        assertTrue(Arrays.asList(MediaQualityFlags.OFF).contains("34514::0"));
        assertTrue(Arrays.asList(MediaQualityFlags.OFF).contains("104291::1"));
        assertTrue(MediaQualityFlags.NUMBERS.containsKey("34514::39"));
        assertTrue(MediaQualityFlags.NUMBERS.containsKey("34514::40"));
        // Photos zoom at their high resolution version.
        assertTrue(Arrays.asList(MediaQualityFlags.ON).contains("123222::0"));
        // Chats send and show HD.
        assertTrue(Arrays.asList(MediaQualityFlags.ON).contains("77390::18"));
        assertTrue(Arrays.asList(MediaQualityFlags.ON).contains("77390::20"));
        // Uploads are 1440p or more.
        assertTrue(Arrays.asList(MediaQualityFlags.ON).contains("23744::0"));
        assertTrue(Arrays.asList(MediaQualityFlags.ON).contains("117622::0"));
        // The lower carousel caps are off so the higher ones decide.
        assertFalse(Arrays.asList(MediaQualityFlags.ON).contains("117622::2"));
        assertTrue(Arrays.asList(MediaQualityFlags.OFF).contains("117622::2"));
    }
}
