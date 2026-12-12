package com.wasl.social

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

object SK {
 const val LOCK_ENABLED="lock_enabled"; const val LOCK_BIOMETRIC="lock_biometric"; const val LOCK_PIN_HASH="lock_pin_hash"; const val LOCK_PIN_SALT="lock_pin_salt"; const val LOCK_PIN_LEN="lock_pin_len"; const val LOCK_TIMEOUT="lock_timeout"
 const val SCREEN_SECURE="screen_secure"; const val HIDE_NOTIF="hide_notif_content"; const val VIS_LAST_SEEN="vis_last_seen"; const val VIS_ONLINE="vis_online"; const val HIDE_TYPING="hide_typing"; const val HIDE_READ="hide_read_receipts"; const val WHO_ADD_GROUPS="who_add_groups"; const val WHO_MESSAGE="who_message_first"; const val DISAPPEAR="default_disappear"; const val SELF_DESTRUCT="self_destruct_months"; const val DISGUISE="disguise"; const val LINK_PREVIEW="link_preview"
 const val FONT_SCALE="font_scale"; const val CHAT_BG_TYPE="chat_bg_type"; const val CHAT_BG_VALUE="chat_bg_value"; const val BUBBLE_SENT="bubble_sent"; const val BUBBLE_RECV="bubble_recv"; const val BUBBLE_RADIUS="bubble_radius"; const val ENTER_SEND="enter_to_send"; const val AUTO_ARCHIVE="auto_archive_keep_hidden"; const val FOLDERS="chat_folders"; const val TRANSLATE="translate_enabled"; const val TRANSLATE_TARGET="translate_target"; const val EDIT_MSG="edit_messages"; const val EDIT_WINDOW="edit_window"; const val SCHEDULED="scheduled_enabled"; const val QUICK="quick_replies"; const val SWIPE_LEFT="swipe_left"; const val SWIPE_RIGHT="swipe_right"
 const val POST_PRIVACY="post_default_privacy"; const val COMMENTS_WHO="comments_who"; const val BAD_WORDS="bad_words"; const val TAGS_REVIEW="tags_review"; const val HIDE_LIKES="hide_like_counts"; const val FEED_ORDER="feed_order"; const val MUTED_WORDS="muted_words"; const val ARCHIVE_POSTS="archive_old_posts"; const val COLLECTIONS="bookmark_collections"; const val BLOCK_DL="block_media_download"
 const val THEME_MODE="theme_mode"; const val AMOLED="amoled"; const val ACCENT="accent_color"; const val FONT="app_font"; const val NAV_ITEMS="nav_items"; const val ANIMATIONS="animations"; const val TIME_24="time_format"; const val LANGUAGE="app_language"; const val EMOJI="emoji_style"
 const val DND_UNTIL="dnd_until"; const val TONE_MSG="tone_msg"; const val TONE_POST="tone_post"; const val VIBRATION="vibration"; const val BANNERS="in_app_banners"; const val SOUNDS="in_app_sounds"; const val NOTIFY_JOINED="notify_contact_joined"; const val GROUP_MENTIONS="groups_mentions_only"
 const val MEDIA_DELETE_DAYS="media_delete_days"; const val DL_MOBILE="dl_mobile"; const val DL_WIFI="dl_wifi"; const val DL_ROAMING="dl_roaming"; const val UP_IMAGE="upload_image_quality"; const val UP_VIDEO="upload_video_quality"; const val DATA_SAVER="data_saver"; const val SAVE_GALLERY="save_to_gallery"; const val NET_BASE_RX="net_base_rx"; const val NET_BASE_TX="net_base_tx"
 const val VIDEO_AUTOPLAY="video_autoplay"; const val VIDEO_MUTED="video_muted"; const val RAISE_SPEAK="raise_to_speak"; const val VOICE_SPEED="voice_speed"; const val PROXIMITY="proximity_sensor"; const val CAM_FLASH="cam_flash"; const val CAM_GRID="cam_grid"; const val CAM_FRONT="cam_front"; const val NOISE="noise_suppress"
 const val PROXY_ON="proxy_on"; const val PROXY_TYPE="proxy_type"; const val PROXY_HOST="proxy_host"; const val PROXY_PORT="proxy_port"; const val DOH_ON="doh_on"; const val DOH_URL="doh_url"; const val BG_SYNC="background_sync"; const val OFFLINE_Q="offline_queue"
 const val EYE="eye_comfort"; const val EYE_LEVEL="eye_level"; const val CONTRAST="high_contrast"; const val READER="screen_reader_opt"; const val ONE_HAND="one_handed"; const val CONFIRM_MEDIA="confirm_media_send"
 const val LABS="labs_enabled"; const val LAB_COMPACT="lab_compact_cards"; const val LAB_COMPOSER="lab_new_composer"; const val IN_APP_BROWSER="in_app_browser"; const val LOW_RAM="low_ram"
 const val AI_SUMMARY="ai_summarize"; const val AI_COMPOSE="ai_compose"; const val AI_TONE="ai_tone"; const val AWAY_ON="away_on"; const val AWAY_MSG="away_message"; const val AWAY_MODE="away_mode"; const val AWAY_FROM="away_from"; const val AWAY_TO="away_to"; const val BED_ON="bedtime_on"; const val BED_HOUR="bedtime_hour"; const val BED_SHOWN="bedtime_shown"; const val VAULT_POSTS="vault_post_ids"
}
private val localOnly=setOf(SK.LOCK_PIN_HASH,SK.LOCK_PIN_SALT,SK.PROXY_HOST,SK.PROXY_PORT,SK.TONE_MSG,SK.TONE_POST,SK.CHAT_BG_VALUE,SK.NET_BASE_RX,SK.NET_BASE_TX)
class SettingsStore(context:Context){
 private val prefs=context.applicationContext.getSharedPreferences("wasl_settings",Context.MODE_PRIVATE)
 private val flow=MutableStateFlow(0); val tick=flow.asStateFlow()
 // Read through SharedPreferences.all instead of typed getters: older app versions
 // may have stored a setting using a different primitive type. Android's typed
 // getters throw ClassCastException in that case and used to crash this screen.
 fun bool(k:String,d:Boolean=false):Boolean=when(val v=prefs.all[k]){
  is Boolean->v
  is Number->v.toInt()!=0
  is String->when(v.lowercase()){ "true","1","yes"->true; "false","0","no"->false; else->d }
  else->d
 }
 fun str(k:String,d:String=""):String=when(val v=prefs.all[k]){
  is String->v
  is Boolean,is Number->v.toString()
  else->d
 }
 fun int(k:String,d:Int=0):Int=when(val v=prefs.all[k]){
  is Number->v.toInt()
  is String->v.toIntOrNull()?:d
  is Boolean->if(v)1 else 0
  else->d
 }
 fun long(k:String,d:Long=0L):Long=when(val v=prefs.all[k]){
  is Number->v.toLong()
  is String->v.toLongOrNull()?:d
  is Boolean->if(v)1L else 0L
  else->d
 }
 fun float(k:String,d:Float=0f):Float=when(val v=prefs.all[k]){
  is Number->v.toFloat()
  is String->v.toFloatOrNull()?:d
  else->d
 }
 fun put(k:String,v:Any){val e=prefs.edit();when(v){is Boolean->e.putBoolean(k,v);is String->e.putString(k,v);is Int->e.putInt(k,v);is Long->e.putLong(k,v);is Float->e.putFloat(k,v);else->return};e.apply();flow.value++}
 fun list(k:String)=runCatching{val a=JSONArray(str(k,"[]"));List(a.length()){a.getString(it)}}.getOrDefault(emptyList())
 fun putList(k:String,v:List<String>)=put(k,JSONArray(v).toString())
 fun exportJson():JSONObject=JSONObject().also{o->prefs.all.forEach{(k,v)->if(k !in localOnly&&v!=null)o.put(k,v)}}
 fun importJson(o:JSONObject){val e=prefs.edit();o.keys().forEach{k->if(k !in localOnly){when(val v=o.opt(k)){is Boolean->e.putBoolean(k,v);is String->e.putString(k,v);is Int->e.putInt(k,v);is Long->e.putLong(k,v);is Double->e.putFloat(k,v.toFloat())}}};e.apply();flow.value++}
 fun reset(){val e=prefs.edit();val keep=prefs.all.filterKeys{it.startsWith("lock_")||it==SK.LOCK_PIN_HASH||it==SK.LOCK_PIN_SALT};e.clear();keep.forEach{(k,v)->when(v){is String->e.putString(k,v);is Boolean->e.putBoolean(k,v);is Int->e.putInt(k,v)}};e.apply();flow.value++}
}
val LocalSettings = staticCompositionLocalOf<SettingsStore> { error("SettingsStore is not provided") }

data class AppColors(
    val bg: Color, val card: Color, val text: Color, val sub: Color,
    val accent: Color, val border: Color, val danger: Color, val dark: Boolean
)

val LocalAppColors = staticCompositionLocalOf {
    AppColors(
        Color(0xFF101923), Color(0xFF1E2A36), Color.White, Color(0xFF91A0AE),
        Color(0xFF69B8EA), Color(0xFF344657), Color(0xFFFF6477), true
    )
}

@Composable
fun ProvideAppSettings(store: SettingsStore, content: @Composable () -> Unit) {
    val tick by store.tick.collectAsState()
    val mode = store.str(SK.THEME_MODE, "dark")
    val dark = when (mode) { "light" -> false; "system" -> isSystemInDarkTheme(); else -> true }
    val colors = remember(tick, dark) {
        val bg = if (dark) Color(0xFF101923) else Color(0xFFF4F6FA)
        val card = if (dark) Color(0xFF1E2A36) else Color.White
        val text = if (dark) Color.White else Color(0xFF18202A)
        val sub = if (dark) Color(0xFF91A0AE) else Color(0xFF66717E)
        val accent = runCatching {
            Color(android.graphics.Color.parseColor(store.str(SK.ACCENT, "#69B8EA")))
        }.getOrDefault(Color(0xFF69B8EA))
        AppColors(
            bg, card, text, sub, accent,
            if (dark) Color(0xFF344657) else Color(0xFFE1E6EC),
            Color(0xFFFF6477), dark
        )
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalSettings provides store,
        LocalAppColors provides colors,
        content = content
    )
}
