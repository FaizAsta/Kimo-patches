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

public class MetaAiFlagsTest {
    // A mobile config id and the index of one of its parameters, as HookFlags reads them.
    private static final Pattern FLAG = Pattern.compile("\\d+::\\d+");

    @Test
    public void everyFlagIsAConfigAndParameterId() {
        for (String flag : MetaAiFlags.OFF) assertTrue(flag, FLAG.matcher(flag).matches());
        for (String flag : MetaAiFlags.ON) assertTrue(flag, FLAG.matcher(flag).matches());
    }

    @Test
    public void noFlagIsListedTwiceOrInBothGroups() {
        Set<String> seen = new HashSet<>();
        for (String flag : MetaAiFlags.OFF) assertTrue("Listed twice: " + flag, seen.add(flag));
        for (String flag : MetaAiFlags.ON) assertTrue("Listed twice or in both groups: " + flag, seen.add(flag));
    }

    @Test
    public void applyForcesTheFirstGroupOffAndTheSecondOn() {
        Map<String, Boolean> flags = new HashMap<>();
        MetaAiFlags.apply(flags);

        assertEquals(MetaAiFlags.OFF.length + MetaAiFlags.ON.length, flags.size());
        for (String flag : MetaAiFlags.OFF) assertEquals(flag, Boolean.FALSE, flags.get(flag));
        for (String flag : MetaAiFlags.ON) assertEquals(flag, Boolean.TRUE, flags.get(flag));
    }

    @Test
    public void applyLeavesOtherFlagsAlone() {
        Map<String, Boolean> flags = new HashMap<>();
        flags.put("81826::0", true);
        flags.put("110800::0", false);
        MetaAiFlags.apply(flags);

        assertEquals(Boolean.TRUE, flags.get("81826::0"));
        assertEquals(Boolean.FALSE, flags.get("110800::0"));
    }

    @Test
    public void coversTheMainMetaAiSurfaces() {
        // Search, chat entry points, the AI discovery menu in Reels and the share sheet.
        for (String flag : Arrays.asList("62485::0", "59918::2", "109730::0", "122162::3", "70108::0")) {
            assertTrue(flag, Arrays.asList(MetaAiFlags.OFF).contains(flag));
        }
        // The killswitches that remove Meta AI from search and sharing.
        for (String flag : Arrays.asList("75278::5", "92518::2", "122162::1")) {
            assertTrue(flag, Arrays.asList(MetaAiFlags.ON).contains(flag));
        }
        assertFalse(Arrays.asList(MetaAiFlags.OFF).contains("75278::5"));
    }
}
