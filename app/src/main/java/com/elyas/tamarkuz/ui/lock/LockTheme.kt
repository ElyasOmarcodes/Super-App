package com.elyas.tamarkuz.ui.lock

import androidx.compose.ui.graphics.Color

enum class KeyStyle { GLASS, LETTERS, PLAIN, TONAL, OUTLINE, TILE, INK }

enum class HeaderStyle { ICON, BIG_CLOCK, STACKED_CLOCK, THIN_CLOCK }

/**
 * The looks a lock screen can wear. Each is a whole design: its backdrop
 * (drawn in LockBackdrop), the shape of its keys and its header.
 */
enum class LockTheme(
    val title: String,
    val subtitle: String,
    val header: HeaderStyle,
    val keys: KeyStyle,
    val ink: Color,
    val accent: Color,
    /** A flat colour close to the backdrop, for text on top of [ink]-coloured buttons. */
    val base: Color,
) {
    TAMARKUZ("تمرکز", "زموږ خپل رنګونه", HeaderStyle.ICON, KeyStyle.GLASS, Color.White, Color.White, Color(0xFF7F52FF)),
    ONEUI("وان یو آی 9.5", "د سامسونګ د نوي اپلاک په بڼه", HeaderStyle.BIG_CLOCK, KeyStyle.PLAIN, Color.White, Color.White, Color(0xFF5B4B9A)),
    GALAXY("ګلکسي", "د سامسونګ په سټایل", HeaderStyle.BIG_CLOCK, KeyStyle.PLAIN, Color.White, Color(0xFFBFD4FF), Color(0xFF1B2A6B)),
    GLASS("ښیښه", "د ایفون په سټایل", HeaderStyle.THIN_CLOCK, KeyStyle.LETTERS, Color.White, Color.White, Color(0xFF0B5C7A)),
    PIXEL("پکسل", "د ګوګل په سټایل", HeaderStyle.STACKED_CLOCK, KeyStyle.TONAL, Color(0xFF2B1B4D), Color(0xFF6A47B8), Color(0xFFF3EAFF)),
    MOUNTAINS("غرونه", "د ماښام لمر او غرونه", HeaderStyle.BIG_CLOCK, KeyStyle.GLASS, Color.White, Color(0xFFFFD9A0), Color(0xFF4A2352)),
    AURORA("شفق", "د قطب رڼاوې او ستوري", HeaderStyle.THIN_CLOCK, KeyStyle.GLASS, Color.White, Color(0xFF7CFFD0), Color(0xFF062B33)),
    TILE("کاشي", "د لرغوني هنر ستوري", HeaderStyle.ICON, KeyStyle.TILE, Color(0xFFFFF3D6), Color(0xFFE9C46A), Color(0xFF06363B)),
    AMOLED("تور", "بشپړ تور، نیون کرښې", HeaderStyle.BIG_CLOCK, KeyStyle.OUTLINE, Color.White, Color(0xFFB18CFF), Color.Black),
    PAPER("کتابچه", "د مطالعې لپاره ارام کاغذ", HeaderStyle.STACKED_CLOCK, KeyStyle.INK, Color(0xFF35291F), Color(0xFFB4532A), Color(0xFFF7EFDF)),
    PHOTO("خپل انځور", "له ګالرۍ څخه", HeaderStyle.BIG_CLOCK, KeyStyle.GLASS, Color.White, Color.White, Color(0xFF222230));

    val isLight: Boolean get() = this == PIXEL || this == PAPER
}
