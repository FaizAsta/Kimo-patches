/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.devFlags;

import java.util.Map;

/**
 * Feature flags that switch Meta AI off, as found in Instagram 456.0.0.53.78.
 *
 * <p>The first group is made up of flags that show an AI entry point, prompt, upsell or tool, so they are forced
 * off. The second group is made up of flags that remove or kill an AI surface, so they are forced on. Flags a
 * build does not have are never read, which makes an entry harmless on other versions.
 */
final class MetaAiFlags {
    /** Flags forced off. */
    static final String[] OFF = {
            "59918::2", // ig_direct_ai_agents::is_new_chat_entrypoint_enabled
            "59918::39", // ig_direct_ai_agents::search_entrypoints_enabled
            "59918::46", // ig_direct_ai_agents::is_boosting_meta_ai_in_omnipicker_enabled
            "59918::59", // ig_direct_ai_agents::is_horizontal_icebreaker_enabled
            "59918::61", // ig_direct_ai_agents::imagine_animate_mustache_enabled
            "62449::45", // android_igd_search_h2_2023::show_meta_ai_nux_toast_igd_search
            "62485::0", // igd_android_gen_ai_search_xstack::meta_ai_null_state_prompts_enabled
            "62485::4", // igd_android_gen_ai_search_xstack::meta_ai_typeahead_prompts_enabled
            "62485::5", // igd_android_gen_ai_search_xstack::boost_meta_ai_typeahead_prompts
            "62485::11", // igd_android_gen_ai_search_xstack::show_meta_ai_on_search_query_state
            "70108::0", // igd_android_meta_ai_discovery::is_enabled
            "71155::6", // ig_android_direct_ai_agent_chats::ai_chats_new_badge_enabled
            "71628::0", // ig4a_ai_agents_story_sharing::sticker_bottom_cta_enabled
            "72519::10", // ig_android_meta_ai_intent_detection::imagine_this_long_press_enabled
            "72519::11", // ig_android_meta_ai_intent_detection::imagine_this_long_press_mustache_upsell_enabled
            "72519::18", // ig_android_meta_ai_intent_detection::try_it_mustache_cta_enabled
            "73643::0", // ig_ai_agents_discovery_retention_mimicry::can_show_imagine_mustache_text
            "73643::1", // ig_ai_agents_discovery_retention_mimicry::can_show_meta_ai_mustache_text
            "74933::17", // ig_client_search_meta_ai_integration_new::is_android_enabled
            "74933::36", // ig_client_search_meta_ai_integration_new::android_hcm_header_donut_enabled
            "75278::0", // ig_android_meta_ai_auto_popup::is_enabled
            "75278::9", // ig_android_meta_ai_auto_popup::is_imagine_autopopup_substring_case_enabled
            "76479::0", // igd_metaai_composer_entrypoint::enable_in_overflow
            "77059::11", // ig_ai_agents_group_chat_android::show_ai_agents_when_creating_group_chat_from_thread_settings
            "77059::14", // ig_ai_agents_group_chat_android::show_ai_agents_when_creating_group_chat_from_chat_titlebar
            "78149::0", // igd_android_thread_meta_ai_improvements::is_invoke_meta_ai_on_paste_enabled
            "78149::1", // igd_android_thread_meta_ai_improvements::is_long_press_link_image_ask_meta_ai_enabled
            "78149::2", // igd_android_thread_meta_ai_improvements::is_long_press_link_image_summarize_meta_ai_enabled
            "78970::1", // ig_meta_ai_cdd_comments_sheet::android_enabled
            "78970::37", // ig_meta_ai_cdd_comments_sheet::android_enable_captions_sheet
            "78970::38", // ig_meta_ai_cdd_comments_sheet::android_enable_captions_sheet_pills
            "80654::1", // ig_meta_ai_cdd_reels_viewer::android_enabled
            "80654::37", // ig_meta_ai_cdd_reels_viewer::android_show_cdd_when_none_fits
            "91489::6", // igd_meta_ai_overflow_context_menu::android_send_to_meta_ai_enabled
            "93548::1", // ig_client_search_account_hcm_long_term_holdout::is_android_enabled
            "93786::0", // igd_android_c50::metaai_thread_details_entrypoint
            "94598::84", // ig_search_client_multi_turn_search::android_force_hcm_optimistic_render
            "96235::1", // wearables_ig_meta_ai_entrypoints::android_info_page_enabled
            "96543::0", // igd_meta_ai_celebration_intent::android_enable_celebration_entrypoint
            "105426::21", // igd_android_kai::enable_group_creation_entrypoint
            "105426::27", // igd_android_kai::command_upsell
            "105426::41", // igd_android_kai::enable_mustache_text
            "108911::19", // ig_android_meta_ai_v2::enable_chat_history_nux_banner
            "109730::0", // ig_android_ai_discovery_menu::is_ai_discovery_menu_enabled
            "110316::0", // ig_meta_ai_mentions::meta_ai_invocation_in_comments_enabled
            "110316::1", // ig_meta_ai_mentions::no_comments_invocation_hint
            "110316::11", // ig_meta_ai_mentions::composer_hint_upsell
            "119736::6", // ig_search_meta_ai_upsell::is_android_meta_ai_app_upsell_enabled
            "121836::0", // igd_meta_ai_upsell::try_new_app_subtitle_enabled
            "122162::2", // ig_android_meta_ai_2_share_sheet::pin_meta_ai_enabled
            "122162::3", // ig_android_meta_ai_2_share_sheet::post_sharing_enabled
            "128853::13", // ig_ai_search_android_multi_turn_h2_26::hcm_sources_pill_enabled
            "145349::1", // ig4a_meta_ai_share_tile::retention_enabled
            "145349::3", // ig4a_meta_ai_share_tile::acquisition_enabled
            "55426::0", // igd_ai_stickers::is_enabled
            "55426::26", // igd_ai_stickers::should_show_sticker_tray_entrypoint
            "55426::27", // igd_ai_stickers::static_entrypoint_enabled
            "61103::0", // igd_android_gen_ai_search::null_state_enabled
            "61103::4", // igd_android_gen_ai_search::query_state_enabled
            "61103::8", // igd_android_gen_ai_search::omnipicker_query_state_enabled
            "62485::15", // igd_android_gen_ai_search_xstack::search_null_state_prompts_cloud_enabled
            "62485::21", // igd_android_gen_ai_search_xstack::show_meta_ai_spin_animation_in_search
            "62485::23", // igd_android_gen_ai_search_xstack::show_meta_ai_flip_animation_in_inbox
            "62485::24", // igd_android_gen_ai_search_xstack::show_meta_ai_spin_animation_in_inbox
            "62485::31", // igd_android_gen_ai_search_xstack::enable_meta_ai_sparkle_send_icon
            "62485::42", // igd_android_gen_ai_search_xstack::show_meta_ai_invocation_brazil_nux
            "65591::0", // ig_android_imagine_create::enabled_in_direct_overflow
            "65591::2", // ig_android_imagine_create::enabled_in_unified_composer
            "65591::6", // ig_android_imagine_create::enable_editing_in_stories_gallery_destination_bar
            "65591::7", // ig_android_imagine_create::enabled_bloks_in_stories_gallery_destination_bar
            "68355::0", // igd_android_write_with_ai_launcher::enable_feature
            "70348::0", // igd_ai_stickers_w_fbidv2::enable_long_press_sticker_to_animate
            "70348::4", // igd_ai_stickers_w_fbidv2::enable_long_press_visual_text_sticker_to_animate
            "70413::4", // ig_android_meta_ai_direct::show_new_nux
            "70413::13", // ig_android_meta_ai_direct::voice_full_duplex_enabled
            "70413::30", // ig_android_meta_ai_direct::meta_ai_voice_centralized_voice_surface_enabled
            "70413::35", // ig_android_meta_ai_direct::enable_meta_ai_aura_animation
            "70841::0", // ig_android_ai_rewrite_launcher::is_enabled
            "70841::1", // ig_android_ai_rewrite_launcher::is_image_enabled
            "70841::6", // ig_android_ai_rewrite_launcher::is_streaming_enabled
            "70841::10", // ig_android_ai_rewrite_launcher::is_story_replies_text_enabled
            "70841::13", // ig_android_ai_rewrite_launcher::is_streaming_multimodal_enabled
            "70841::14", // ig_android_ai_rewrite_launcher::is_comments_rewrite_highlight_enabled
            "70841::22", // ig_android_ai_rewrite_launcher::is_story_replies_image_enabled
            "71155::0", // ig_android_direct_ai_agent_chats::is_direct_entry_point_enabled
            "71155::3", // ig_android_direct_ai_agent_chats::ai_home_v2_tooltip_enabled
            "71155::8", // ig_android_direct_ai_agent_chats::ai_home_rediscovery_tooltip_enabled
            "71628::1", // ig4a_ai_agents_story_sharing::create_image_with_meta_ai_cta_enabled
            "71628::2", // ig4a_ai_agents_story_sharing::chat_with_meta_ai_cta_enabled
            "71935::0", // igd_android_meta_ai_memu_config::is_enabled
            "71935::3", // igd_android_meta_ai_memu_config::is_imagine_me_enabled
            "72016::0", // igd_ai_themes::is_ai_themes_entrypoint_enabled
            "72016::1", // igd_ai_themes::is_ai_themes_consumption_entrypoint_enabled
            "73079::0", // ig4a_ai_themes::enable_entrypoint
            "73643::8", // ig_ai_agents_discovery_retention_mimicry::meta_ai_forward_slash_enabled
            "73825::0", // ig_direct_meta_ai_imagine::edit_with_ai_enabled
            "73825::1", // ig_direct_meta_ai_imagine::imagine_overflow_genai_enabled
            "73825::3", // ig_direct_meta_ai_imagine::meta_ai_enable_animate
            "73825::4", // ig_direct_meta_ai_imagine::meta_ai_enable_flash
            "73825::5", // ig_direct_meta_ai_imagine::meta_ai_enable_memu
            "73825::8", // ig_direct_meta_ai_imagine::meta_ai_enable_emu_edit
            "73825::9", // ig_direct_meta_ai_imagine::reimagine_enabled
            "73957::1", // ig_android_imagine_stories::is_imagine_enabled
            "73957::2", // ig_android_imagine_stories::is_memu_enabled
            "73957::3", // ig_android_imagine_stories::is_gallery_entrypoint_enabled
            "73957::4", // ig_android_imagine_stories::is_sticker_tray_entrypoint_enabled
            "73957::5", // ig_android_imagine_stories::is_memu_sticker_entrypoint_enabled
            "73957::6", // ig_android_imagine_stories::is_bottom_sheet_entrypoint_enabled
            "73957::26", // ig_android_imagine_stories::is_emu_edit_enabled
            "73957::60", // ig_android_imagine_stories::is_precapture_entrypoint_enabled
            "74896::4", // ig4a_edit_with_ai_entrypoints::enable_long_press_for_user_images
            "74896::5", // ig4a_edit_with_ai_entrypoints::enable_long_press_for_user_images_from_self
            "74896::6", // ig4a_edit_with_ai_entrypoints::enable_media_viewer_for_user_images
            "74896::8", // ig4a_edit_with_ai_entrypoints::enable_media_viewer_for_user_images_from_self
            "74896::9", // ig4a_edit_with_ai_entrypoints::enable_long_press_for_user_images_from_self_in_meta_ai_chat
            "74896::10", // ig4a_edit_with_ai_entrypoints::enable_media_viewer_for_user_images_from_self_in_meta_ai_chat
            "74896::21", // ig4a_edit_with_ai_entrypoints::enable_pre_send_editing_from_gallery
            "74896::22", // ig4a_edit_with_ai_entrypoints::enable_pre_send_editing_from_camera
            "75252::1", // ig_client_search_meta_ai_hcm_fbigid::is_android_enabled
            "75252::70", // ig_client_search_meta_ai_hcm_fbigid::media_summary_enabled
            "75278::6", // ig_android_meta_ai_auto_popup::is_enabled_for_meta_case_only
            "76479::1", // igd_metaai_composer_entrypoint::enable_as_composer_button
            "76608::0", // ig_android_sharing_genai_expander::is_expander_enabled
            "76608::8", // ig_android_sharing_genai_expander::is_expander_enabled_tier2
            "76958::2", // igd_ai_profile_picture_creation::entry_point_enabled
            "77059::13", // ig_ai_agents_group_chat_android::enable_thread_titlebar_creation_entrypoint
            "77870::0", // ig_meta_ai_sharing_improvements_mc::enable_click_atmetaai_to_prepend_ataicommand_to_composer
            "77870::1", // ig_meta_ai_sharing_improvements_mc::enable_invoke_metaai_forward_slash_in_composer
            "78099::0", // igd_android_imagine_w_igidv2::enable_left_composer_entrypoint
            "78669::0", // igd_android_genai_new_messages_summary::is_enabled
            "78669::14", // igd_android_genai_new_messages_summary::enable_inbox_thread_entrypoint
            "78669::16", // igd_android_genai_new_messages_summary::enable_in_thread_pill
            "78699::0", // meta_ai_ig_no_space_invocation::enable_no_space_invocation
            "78699::1", // meta_ai_ig_no_space_invocation::enable_auto_invoke_when_meta_ai_completly_typed
            "79859::0", // ig_android_mai_imagine::enable_memu_stickers_entrypoint
            "79859::1", // ig_android_mai_imagine::show_imagine_gallery_entrypoint
            "79859::5", // ig_android_mai_imagine::enable_memu_stickers_mimicry
            "79859::9", // ig_android_mai_imagine::enable_memu_stickers_new_badge
            "79859::10", // ig_android_mai_imagine::enable_memu_stickers_tooltip
            "79859::11", // ig_android_mai_imagine::enable_memu_stickers_nux
            "79859::12", // ig_android_mai_imagine::enable_memu_sticker_forwarding
            "79859::13", // ig_android_mai_imagine::show_imagine_composer_gallery_ai_thread
            "79859::14", // ig_android_mai_imagine::show_canvas_ai_thread_composer_button
            "79859::17", // ig_android_mai_imagine::enable_canvas_create_long_press
            "79859::18", // ig_android_mai_imagine::enable_imagine_canvas_tooltip
            "79859::21", // ig_android_mai_imagine::enable_imagine_canvas_rail_entry
            "79859::22", // ig_android_mai_imagine::enable_imagine_canvas_edit
            "79859::23", // ig_android_mai_imagine::enable_imagine_canvas_gallery
            "79859::24", // ig_android_mai_imagine::enable_imagine_gallery_mai_chat
            "79859::26", // ig_android_mai_imagine::enable_imagine_canvas_fnf
            "79859::28", // ig_android_mai_imagine::enabled_imagine_canvas_v1p5
            "80115::0", // ig_android_imagine_stories_non_us::is_bottom_sheet_entrypoint_enabled
            "80115::1", // ig_android_imagine_stories_non_us::is_gallery_entrypoint_enabled
            "80115::2", // ig_android_imagine_stories_non_us::is_imagine_enabled
            "80115::3", // ig_android_imagine_stories_non_us::is_sticker_tray_entrypoint_enabled
            "81907::0", // ig_android_stories_ai_edit::is_postcap_entrypoint_enabled
            "81907::2", // ig_android_stories_ai_edit::show_postcap_entrypoint_in_toolbar
            "81907::3", // ig_android_stories_ai_edit::is_mimicry_enabled
            "81907::22", // ig_android_stories_ai_edit::is_v2v_restyle_enabled_stories
            "81907::23", // ig_android_stories_ai_edit::is_postcap_entrypoint_enabled_non_us
            "81907::34", // ig_android_stories_ai_edit::is_sticker_creation_enabled
            "81907::41", // ig_android_stories_ai_edit::is_restyle_deeplink_enabled
            "81907::42", // ig_android_stories_ai_edit::is_history_bottom_sheet_enabled
            "81907::44", // ig_android_stories_ai_edit::is_restyle_ayt_participation_enabled
            "81907::49", // ig_android_stories_ai_edit::is_gallery_entrypoint_enabled
            "81995::0", // ig_android_ai_characters_consumption::is_enabled
            "81995::5", // ig_android_ai_characters_consumption::is_ai_edit_screen_enabled
            "81995::24", // ig_android_ai_characters_consumption::is_ai_profile_picture_ig_entry_enabled
            "81995::28", // ig_android_ai_characters_consumption::enable_ai_settings_profile_action
            "81995::40", // ig_android_ai_characters_consumption::enable_prompt_to_create_for_reels
            "81995::49", // ig_android_ai_characters_consumption::ai_editing_reels_creation_enabled
            "82374::0", // ig_android_genai_ai_filter::is_postcap_entrypoint_enabled
            "82374::7", // ig_android_genai_ai_filter::is_entrypoint_in_overflow
            "82374::13", // ig_android_genai_ai_filter::is_precapture_enabled
            "82734::2", // igd_android_ai_group_activities::enable_sharing_activities_in_direct_messages
            "82734::6", // igd_android_ai_group_activities::enable_scenes_discovery_sheet
            "82734::9", // igd_android_ai_group_activities::enable_rpg_scenes
            "82901::0", // igd_ai_memory_settings::manage_memory_settings_enabled
            "82901::1", // igd_ai_memory_settings::ai_characters_manage_memory_settings_enabled
            "82976::0", // igd_ai_connected_apps_settings::thread_details_setting_enabled
            "83278::0", // meta_ai_media_share_sheet::is_enabled
            "86926::0", // igd_meta_ai_dr_suggested_prompts_fnf_thread::is_enabled
            "87017::1", // ai_media_search::is_enabled
            "89139::0", // igd_android_ai_button_rail::enabled
            "91489::2", // igd_meta_ai_overflow_context_menu::send_to_meta_ai_enabled
            "91489::3", // igd_meta_ai_overflow_context_menu::send_to_meta_ai_eligible_on_prompt
            "91489::4", // igd_meta_ai_overflow_context_menu::send_to_meta_ai_eligible_on_prompt_response
            "94663::0", // igd_android_ai_restyle::is_media_viewer_entrypoint_enabled
            "94663::1", // igd_android_ai_restyle::is_long_press_enabled
            "95292::0", // ig_ai_insights_in_thread_details_v2::show_ai_insights_row
            "96953::0", // concord_ig_android_imagine_upsell::enable_c50_imagine_upsell_banner
            "97010::0", // igs2_meta_ai_app_top_position::is_enabled
            "97473::0", // meta_ai_ig_location_ai_summary::is_enabled_on_map
            "105390::1", // ig_stories_ai_transitions::android_enabled
            "105390::4", // ig_stories_ai_transitions::multi_select_entrypoint_enabled
            "105390::14", // ig_stories_ai_transitions::toolbar_entrypoint_enabled
            "105390::15", // ig_stories_ai_transitions::multiselect_entrypoint_enabled
            "105426::0", // igd_android_kai::enable_invocation_nux
            "105426::4", // igd_android_kai::is_side_chat_enabled
            "105426::7", // igd_android_kai::group_chat_enabled
            "105426::32", // igd_android_kai::is_summarize_enabled
            "105426::39", // igd_android_kai::sidechat_button_rail_enabled
            "105657::0", // ig_reels_ai_edit::is_enabled
            "105657::21", // ig_reels_ai_edit::is_camera_entrypoint_enabled
            "105657::26", // ig_reels_ai_edit::is_selection_tray_entrypoint_enabled
            "105657::29", // ig_reels_ai_edit::is_bottomsheet_entrypoint_enabled
            "108777::0", // ig_android_genai_remix::enable_feed_photo_entry
            "108777::2", // ig_android_genai_remix::enable_direct_long_press_entry
            "108777::3", // ig_android_genai_remix::is_feed_long_press_enabled
            "108777::19", // ig_android_genai_remix::enable_feed_header_entry
            "108777::21", // ig_android_genai_remix::enable_direct_long_press_reel_entry
            "108777::22", // ig_android_genai_remix::enable_direct_media_faceswap
            "108885::0", // ig_android_genai_kinetic_sand::is_enabled_for_contextual_backgrounds
            "108885::1", // ig_android_genai_kinetic_sand::is_enabled_for_expander
            "108885::2", // ig_android_genai_kinetic_sand::is_enabled_for_text_restyle
            "108910::3", // ig_comments_ai_bulk_reply::android_ai_bulk_reply_enabled
            "108911::0", // ig_android_meta_ai_v2::is_meta_ai_inbox_threading_enabled
            "108911::6", // ig_android_meta_ai_v2::is_meta_ai_inbox_live_search_enabled
            "109730::15", // ig_android_ai_discovery_menu::enable_one_liner_summary
            "109730::17", // ig_android_ai_discovery_menu::enable_streaming_summary
            "109730::21", // ig_android_ai_discovery_menu::enable_conversation_starters
            "118403::0", // igd_meta_ai_feedback_rail::is_enabled
            "119792::0", // ig_stories_ai_restyle_reveal_sticker::is_enabled
            "119792::2", // ig_stories_ai_restyle_reveal_sticker::is_enabled_on_consumption
            "122162::4", // ig_android_meta_ai_2_share_sheet::is_sharesheet_nux_enabled
            "138223::0", // p92_android_serp_ask_meta_ai::is_enabled
            "138223::1", // p92_android_serp_ask_meta_ai::is_typeahead_suggestion_enabled
            "141553::0", // ig_android_direct_ai_pin_to_top_2026::enabled
    };

    /** Flags forced on. */
    static final String[] ON = {
            "75278::4", // ig_android_meta_ai_auto_popup::is_killswitch_for_ai_without_space_on
            "75278::5", // ig_android_meta_ai_auto_popup::is_killswitch_for_ai_on
            "92518::1", // ig_client_direct_h1_2025_craft::android_hide_donut_in_search
            "92518::2", // ig_client_direct_h1_2025_craft::android_remove_meta_ai_nullstate_prompts
            "92518::6", // ig_client_direct_h1_2025_craft::android_remove_meta_ai_voice_entry_point
            "94598::56", // ig_search_client_multi_turn_search::android_should_remove_meta_ai_donut
            "94598::117", // ig_search_client_multi_turn_search::android_disable_summary_suggestion_pills
            "122162::1", // ig_android_meta_ai_2_share_sheet::force_filter_metaai_ui
    };

    private MetaAiFlags() {
    }

    static void apply(Map<String, Boolean> flags) {
        for (String flag : OFF) flags.put(flag, false);
        for (String flag : ON) flags.put(flag, true);
    }
}
