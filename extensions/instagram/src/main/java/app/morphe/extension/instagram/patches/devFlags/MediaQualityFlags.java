/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.devFlags;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Feature flags that lift Instagram's own limits on media quality, as found in Instagram 456.0.0.53.78.
 *
 * <p>They only remove client side caps, low data modes and downgrades, so the result is still bounded by what
 * Instagram's servers offer: a video that was only encoded at 720p stays at 720p. The flags cover four places:
 * video playback, photo viewing, sending media in chats and uploading or capturing media.
 *
 * <p>The first group is forced on, the second group is forced off, and the third group is made up of numbers.
 * Flags a build does not have are never read, which makes an entry harmless on other versions.
 */
final class MediaQualityFlags {
    /** The widest video, in pixels, that playback may choose. Nothing Instagram serves comes near it. */
    static final long UNCAPPED_WIDTH = 4096;
    /** The best value of a 0 to 100 compression quality. */
    static final long BEST_COMPRESSION_QUALITY = 100;

    /** Flags forced on. */
    static final String[] ON = {
            // Photos can be pinched to zoom at their high resolution version.
            "123222::0", // ig4a_feed_zoom_4k::use_high_res
            "123222::1", // ig4a_feed_zoom_4k::fix_bypass_ram_cache
            "123222::2", // ig4a_feed_zoom_4k::fix_bypass_view_url_match

            // Chats offer the HD toggle, have it on, and show and download the highest resolution.
            "77390::0", // igd_android_media_resolution::hd_toggle_enabled
            "77390::3", // igd_android_media_resolution::hd_rendering_enabled
            "77390::10", // igd_android_media_resolution::persist_hd_toggle_state
            "77390::18", // igd_android_media_resolution::hd_toggle_default_on
            "77390::20", // igd_android_media_resolution::always_dowload_highest_res
            "77390::22", // igd_android_media_resolution::is_sending_original_size_enabled

            // Photos are uploaded at 1440p or more, and as HEIC, which keeps more detail at the same size.
            "23744::0", // ig_android_ensure_1440p_photo_upload::enabled
            "55416::7", // ig_android_heic_upload::enable_heic_upload
            "117622::0", // ig_android_4k_image_upload::carousel_allow_capped_4k
            "117622::4", // ig_android_4k_image_upload::carousel_allow_capped_8k
            // Shows Instagram's own "Upload at highest quality" switch in the media quality settings.
            "91245::0", // ig_android_high_quality_upload_setting_fbid::enabled

            // Videos recorded in the app keep their bitrate and use AV1, and Instants video is kept at full quality.
            "111955::0", // ig_android_camera_save_source_bitrate::enable
            "76431::0", // ig_android_camera_av1::use_av1
            "128296::6", // ig_android_instants_video::enable_video_full_quality
    };

    /** Flags forced off. */
    static final String[] OFF = {
            // Video playback is no longer limited to the width of the screen.
            "34514::0", // qe_ig_android_video_abr_universe::limit_by_device_width
            // Data saver playback no longer drops to the lowest quality, and images are prefetched on a weak network.
            "104291::1", // ig_android_video_perf_low_data_mode_optimization_launcher::override_lowest_quality
            "95553::0", // ig4a_network_quality_disable_image_prefetch::enabled
            // Photos taken in the app are no longer shrunk after capture.
            "98437::0", // ig_camera_android_lower_postcap_resolution::is_enabled
            // The lower caps on carousel photos, so that the higher ones above decide.
            "117622::2", // ig_android_4k_image_upload::carousel_allow_capped_2k
            "117622::3", // ig_android_4k_image_upload::carousel_allow_capped_3k
    };

    /**
     * Numeric flags and their values. mobileConfig has no dedicated int type, so these are read as long.
     */
    static final Map<String, Long> NUMBERS = new LinkedHashMap<>();

    static {
        // Video playback chooses from every width up to this on mobile data and in the inline player.
        NUMBERS.put("34514::39", UNCAPPED_WIDTH); // qe_ig_android_video_abr_universe::max_width_cell
        NUMBERS.put("34514::40", UNCAPPED_WIDTH); // qe_ig_android_video_abr_universe::max_width_inline_player

        // The compression quality of HEIC uploads and of the WebP copy made of a gallery photo for a chat.
        NUMBERS.put("55416::1", BEST_COMPRESSION_QUALITY); // ig_android_heic_upload::quality_param
        NUMBERS.put("80122::1", BEST_COMPRESSION_QUALITY); // igd_webp_device_gallery::webp_compression_quality

        // The compression quality of photos saved after they are captured.
        NUMBERS.put("85233::0", BEST_COMPRESSION_QUALITY); // ig_camera_media_quality_2025::saveimage_image_quality_savecaptured_bitmap
        NUMBERS.put("85233::1", BEST_COMPRESSION_QUALITY); // ig_camera_media_quality_2025::saveimage_image_quality_mediacapture
        NUMBERS.put("85233::2", BEST_COMPRESSION_QUALITY); // ig_camera_media_quality_2025::saveimage_image_quality_direct_sharesheet

        // The compression quality of HD photos and videos sent in chats.
        NUMBERS.put("77390::39", BEST_COMPRESSION_QUALITY); // igd_android_media_resolution::hd_media_min_compression_quality
        NUMBERS.put("77390::40", BEST_COMPRESSION_QUALITY); // igd_android_media_resolution::hd_media_max_compression_quality
    }

    private MediaQualityFlags() {
    }

    /** Forces the first group on and the second group off. */
    static void apply(Map<String, Boolean> flags) {
        for (String flag : ON) flags.put(flag, true);
        for (String flag : OFF) flags.put(flag, false);
    }

    /** Adds the numbers, except for any the user already chose a value for. */
    static void applyNumbers(Map<String, Long> flags) {
        for (Map.Entry<String, Long> number : NUMBERS.entrySet()) {
            flags.putIfAbsent(number.getKey(), number.getValue());
        }
    }
}
