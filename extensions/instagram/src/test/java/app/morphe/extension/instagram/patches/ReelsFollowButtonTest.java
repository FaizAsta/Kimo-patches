package app.morphe.extension.instagram.patches;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ReelsFollowButtonTest {
    @Test
    public void matchesFollowButtonIds() {
        assertTrue(ReelsFollowButton.isFollowIdName("clips_follow_button"));
        assertTrue(ReelsFollowButton.isFollowIdName("follow_button"));
        assertTrue(ReelsFollowButton.isFollowIdName("Clips_Follow_Text"));
    }

    @Test
    public void ignoresIdsThatAreNotTheFollowButton() {
        assertFalse(ReelsFollowButton.isFollowIdName("clips_following_label"));
        assertFalse(ReelsFollowButton.isFollowIdName("clips_followers_count"));
        assertFalse(ReelsFollowButton.isFollowIdName("clips_unfollow_button"));
        assertFalse(ReelsFollowButton.isFollowIdName("clips_author_username"));
        assertFalse(ReelsFollowButton.isFollowIdName(null));
    }

    @Test
    public void recognisesReelsViewsButNotStories() {
        assertTrue(ReelsFollowButton.isClipsIdName("clips_author_info"));
        assertTrue(ReelsFollowButton.isClipsIdName("fragment_clips"));
        assertFalse(ReelsFollowButton.isClipsIdName("reel_viewer_follow_button"));
        assertFalse(ReelsFollowButton.isClipsIdName(null));
    }

    @Test
    public void matchesOnlyThePlainFollowLabel() {
        assertTrue(ReelsFollowButton.isFollowLabel("Follow"));
        assertTrue(ReelsFollowButton.isFollowLabel("  FOLLOW "));
        assertTrue(ReelsFollowButton.isFollowLabel("• Follow"));
        assertTrue(ReelsFollowButton.isFollowLabel("· Follow ·"));
        assertFalse(ReelsFollowButton.isFollowLabel("Following"));
        assertFalse(ReelsFollowButton.isFollowLabel("Follow back"));
        assertFalse(ReelsFollowButton.isFollowLabel(""));
        assertFalse(ReelsFollowButton.isFollowLabel(null));
    }
}
