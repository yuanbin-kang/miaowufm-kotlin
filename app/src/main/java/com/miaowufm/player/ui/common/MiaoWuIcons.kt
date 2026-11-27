package com.miaowufm.player.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import com.miaowufm.player.R

val MiaoWuTopBarNavigationIconSize = 21.33.dp
val MiaoWuSearchAffordanceIconSize = 18.dp

object MiaoWuIcons {
    @DrawableRes val Back = R.drawable.ic_webicon_back
    @DrawableRes val Download = R.drawable.ic_webicon_download
    @DrawableRes val Favorite = R.drawable.ic_webicon_favorite
    @DrawableRes val FavoriteBorder = R.drawable.ic_webicon_favorite
    @DrawableRes val MenuBook = R.drawable.ic_webicon_book
    @DrawableRes val Paid = R.drawable.ic_webicon_coin
    @DrawableRes val Payments = R.drawable.ic_webicon_coin
    @DrawableRes val Coin = R.drawable.ic_webicon_coin
    @DrawableRes val Play = R.drawable.ic_webicon_play
    @DrawableRes val Pause = R.drawable.ic_webicon_pause
    @DrawableRes val Comment = R.drawable.ic_webicon_message
    @DrawableRes val Reply = R.drawable.ic_webicon_reply
    @DrawableRes val Send = R.drawable.ic_webicon_send
    @DrawableRes val Image = R.drawable.ic_comment_image_outline
    @DrawableRes val Emoji = R.drawable.ic_comment_smile_outline
    @DrawableRes val Share = R.drawable.ic_reicon_share
    @DrawableRes val Delete = R.drawable.ic_webicon_trash
    @DrawableRes val DeleteOutline = R.drawable.ic_webicon_trash
    @DrawableRes val Close = R.drawable.ic_webicon_close
    @DrawableRes val Clear = R.drawable.ic_webicon_close
    @DrawableRes val Refresh = R.drawable.ic_webicon_refresh
    @DrawableRes val Search = R.drawable.ic_webicon_search
    @DrawableRes val Headphones = R.drawable.ic_webicon_headphones
    @DrawableRes val MusicNote = R.drawable.ic_webicon_music_note
    @DrawableRes val PlaylistPlay = R.drawable.ic_webicon_playlist
    @DrawableRes val PlayerEngine = R.drawable.ic_webicon_player_engine
    @DrawableRes val QueueMusic = R.drawable.ic_webicon_playlist
    @DrawableRes val EpisodeList = R.drawable.ic_reicon_playlist_minimalistic
    @DrawableRes val DesktopSubtitle = R.drawable.ic_webicon_desktop_subtitle
    @DrawableRes val Subtitle = R.drawable.ic_webicon_subtitle
    @DrawableRes val Detail = R.drawable.ic_webicon_detail
    @DrawableRes val Check = R.drawable.ic_webicon_check
    @DrawableRes val CheckCircle = R.drawable.ic_webicon_check_circle
    @DrawableRes val DoneAll = R.drawable.ic_webicon_check_circle
    @DrawableRes val Error = R.drawable.ic_webicon_error
    @DrawableRes val Info = R.drawable.ic_webicon_info
    @DrawableRes val CertifiedBadge = R.drawable.ic_webicon_verified_medal_star
    @DrawableRes val VerifiedUser = R.drawable.ic_webicon_security
    @DrawableRes val Security = R.drawable.ic_webicon_security
    @DrawableRes val Person = R.drawable.ic_webicon_profile
    @DrawableRes val Profile = R.drawable.ic_webicon_profile
    @DrawableRes val Email = R.drawable.ic_webicon_email
    @DrawableRes val Edit = R.drawable.ic_webicon_edit
    @DrawableRes val Settings = R.drawable.ic_webicon_settings
    @DrawableRes val ThemeMode = R.drawable.ic_webicon_theme_mode
    @DrawableRes val LibraryBooks = R.drawable.ic_webicon_book
    @DrawableRes val Book = R.drawable.ic_webicon_book
    @DrawableRes val Drama = R.drawable.ic_webicon_drama
    @DrawableRes val Comic = R.drawable.ic_webicon_comic
    @DrawableRes val History = R.drawable.ic_webicon_history
    @DrawableRes val NavigateBefore = R.drawable.ic_webicon_chevron_left
    @DrawableRes val NavigateNext = R.drawable.ic_webicon_chevron_right
    @DrawableRes val ChevronRight = R.drawable.ic_webicon_chevron_right
    @DrawableRes val KeyboardArrowRight = R.drawable.ic_webicon_chevron_right
    @DrawableRes val KeyboardArrowDown = R.drawable.ic_webicon_chevron_down
    @DrawableRes val KeyboardArrowUp = R.drawable.ic_webicon_chevron_up
    @DrawableRes val ArrowDownward = R.drawable.ic_webicon_chevron_down
    @DrawableRes val ArrowUpward = R.drawable.ic_webicon_chevron_up
    @DrawableRes val ExpandLess = R.drawable.ic_webicon_chevron_up
    @DrawableRes val ExpandMore = R.drawable.ic_webicon_chevron_down
    @DrawableRes val Visibility = R.drawable.ic_webicon_visibility
    @DrawableRes val VisibilityOff = R.drawable.ic_webicon_visibility_off
    @DrawableRes val OpenInNew = R.drawable.ic_webicon_open_in_new
    @DrawableRes val Place = R.drawable.ic_webicon_location
    @DrawableRes val Contact = R.drawable.ic_webicon_contact
    @DrawableRes val Website = R.drawable.ic_webicon_website
    @DrawableRes val Campaign = R.drawable.ic_webicon_campaign
    @DrawableRes val Cloud = R.drawable.ic_webicon_cloud
    @DrawableRes val Device = R.drawable.ic_webicon_device
    @DrawableRes val WorkspacePremium = R.drawable.ic_webicon_vip
    @DrawableRes val CardGiftcard = R.drawable.ic_webicon_gift
    @DrawableRes val Lock = R.drawable.ic_webicon_lock
    @DrawableRes val TouchApp = R.drawable.ic_webicon_touch
    @DrawableRes val MoreHoriz = R.drawable.ic_webicon_more
    @DrawableRes val Add = R.drawable.ic_reicon_add_outline
    @DrawableRes val Repeat = R.drawable.ic_webicon_repeat
    @DrawableRes val RepeatOne = R.drawable.ic_webicon_repeat_one
    @DrawableRes val PlayOrder = R.drawable.ic_reicon_play_order_sequence
    @DrawableRes val SkipPrevious = R.drawable.ic_webicon_skip_previous
    @DrawableRes val SkipNext = R.drawable.ic_webicon_skip_next
}

@Composable
fun Icon(
    @DrawableRes iconRes: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current
) {
    androidx.compose.material3.Icon(
        painter = painterResource(id = iconRes),
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint
    )
}
