package moe.kirakira.feature.profile

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import moe.kirakira.R
import moe.kirakira.core.image.deliveryImageUrl
import moe.kirakira.data.content.FollowListKind
import moe.kirakira.ui.components.avatar.AccountAvatar
import moe.kirakira.ui.components.button.FollowButton
import moe.kirakira.ui.components.button.KiraButton
import moe.kirakira.ui.components.button.KiraTextButton
import moe.kirakira.ui.components.text.AnimatedCountLabel
import moe.kirakira.ui.components.text.ExpandableText
import moe.kirakira.ui.components.text.UsernameText
import moe.kirakira.ui.navigation.LocalImageSharedScope
import moe.kirakira.ui.navigation.imageSharedBounds
import moe.kirakira.ui.theme.ThemeColorDefaults

internal val profileAvatarSize = 96.dp

@Composable
internal fun ProfileAvatar(
    state: ProfileUiState,
    modifier: Modifier = Modifier,
    size: Dp = profileAvatarSize,
) {
    AccountAvatar(
        url = state.profile.avatar,
        modifier = modifier,
        size = size,
        clipToCircle = LocalImageSharedScope.current == null,
        showLoadingIndicator = true,
    )
}

@Composable
internal fun ProfileHeader(
    state: ProfileUiState,
    bioExpanded: Boolean,
    onBioExpandedChange: (Boolean) -> Unit,
    onFollowingChange: (Boolean) -> Unit,
    onEditProfile: () -> Unit,
    onOpenFollowList: (FollowListKind) -> Unit,
    onOpenAvatar: () -> Unit,
    onOpenBanner: () -> Unit,
    coverRemainderHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val profile = state.profile
    val name = profile.name.ifBlank { stringResource(R.string.content_unknown_author) }
    val bio = profile.signature.takeIf { it.isNotBlank() }
    val background = ThemeColorDefaults.pageBackgroundColor()
    val avatarDescription = stringResource(R.string.profile_view_avatar, name)
    val bannerDescription = stringResource(R.string.profile_view_banner, name)
    val avatarBorder = 4.dp
    val avatarBelowCover = 56.dp
    val avatarAboveCover = profileAvatarSize - avatarBelowCover
    val showStats = state.statsLoading || (state.followingCount != null && state.followerCount != null)
    Column(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .zIndex(1f)
                .semantics { isTraversalGroup = true },
        ) {
            Column(Modifier.fillMaxWidth()) {
                // The image is in the scrolling background; keep its hit target in the header.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(coverRemainderHeight)
                        .clickable(onClickLabel = bannerDescription, onClick = onOpenBanner)
                        .semantics {
                            contentDescription = bannerDescription
                            traversalIndex = 0f
                        },
                )
                // Align the bottom of the touch target with the avatar rim, leaving room for larger text.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = avatarBelowCover + avatarBorder)
                        .background(background)
                        .padding(
                            start = 16.dp + profileAvatarSize + 12.dp,
                            end = 16.dp,
                            top = 8.dp,
                        ),
                    contentAlignment = Alignment.BottomEnd,
                ) {
                    val actionModifier = Modifier
                        .widthIn(min = 120.dp)
                        .semantics { traversalIndex = 2f }
                    if (state.isSelf) {
                        KiraButton(
                            onClick = onEditProfile,
                            modifier = actionModifier,
                        ) {
                            Text(text = stringResource(R.string.profile_edit))
                        }
                    } else {
                        FollowButton(
                            following = state.following,
                            enabled = !state.busy && !state.profile.blockedByOther,
                            loading = state.followingInProgress,
                            onFollowingChange = onFollowingChange,
                            modifier = actionModifier,
                        )
                    }
                }
            }
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 16.dp, top = (coverRemainderHeight - avatarAboveCover).coerceAtLeast(0.dp))
                    .size(profileAvatarSize)
                    .semantics { traversalIndex = 1f },
            ) {
                Box(
                    Modifier
                        .matchParentSize()
                        .drawBehind {
                            val strokeWidth = avatarBorder.toPx()
                            drawCircle(
                                color = background,
                                radius = size.minDimension / 2f + strokeWidth / 2f,
                                style = Stroke(strokeWidth),
                            )
                        },
                )
                ProfileAvatar(
                    state = state,
                    modifier = Modifier.imageSharedBounds(state.avatarKey, viewer = false),
                )
                // Clip only the hit/ripple layer so it cannot crop the shared image animation.
                if (deliveryImageUrl(profile.avatar) != null) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .clip(CircleShape)
                            .clickable(onClickLabel = avatarDescription, onClick = onOpenAvatar)
                            .semantics { contentDescription = avatarDescription },
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(background)
                .padding(
                    start = 16.dp,
                    top = 8.dp,
                    end = 16.dp,
                    bottom = if (showStats && bio == null) 0.dp else 8.dp,
                ),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SelectionContainer {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                if (profile.username.isNotBlank()) {
                    SelectionContainer {
                        UsernameText(
                            username = profile.username,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
            if (showStats) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    ProfileStat(
                        count = state.followingCount,
                        label = stringResource(R.string.me_following_count),
                        onClick = { onOpenFollowList(FollowListKind.FOLLOWING) },
                    )
                    ProfileStat(
                        count = state.followerCount,
                        label = stringResource(R.string.me_followers_count),
                        onClick = { onOpenFollowList(FollowListKind.FOLLOWERS) },
                    )
                }
            }
            if (bio != null) {
                ExpandableText(
                    text = bio,
                    expanded = bioExpanded,
                    onExpandedChange = onBioExpandedChange,
                    modifier = Modifier.padding(top = if (showStats) 4.dp else 12.dp),
                    collapsedMaxLines = 2,
                    style = MaterialTheme.typography.bodyMedium,
                    buttonColors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    trailingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_icon_chevron_down),
                            contentDescription = null,
                            modifier = Modifier
                                .size(ButtonDefaults.IconSize)
                                .rotate(if (bioExpanded) 180f else 0f),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun ProfileStat(count: Int?, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = count?.let { stringResource(R.string.profile_stat_description, it, label) }
    val motion = MaterialTheme.motionScheme
    KiraTextButton(
        onClick = onClick,
        enabled = count != null,
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .semantics {
                if (description == null) {
                    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                } else {
                    contentDescription = description
                }
            },
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        contentPadding = PaddingValues(0.dp),
    ) {
        AnimatedContent(
            targetState = count,
            contentKey = { it != null },
            contentAlignment = Alignment.CenterStart,
            transitionSpec = {
                (fadeIn(motion.fastEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()))
                    .using(SizeTransform { _, _ -> motion.fastSpatialSpec() })
            },
            label = "profileStatCount",
        ) { displayedCount ->
            if (displayedCount == null) {
                Spacer(
                    Modifier
                        .size(width = 24.dp, height = 8.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant, CircleShape),
                )
            } else {
                AnimatedCountLabel(
                    count = displayedCount.toLong(),
                    template = stringResource(R.string.animated_count),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
