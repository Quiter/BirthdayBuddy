package com.heckmannch.birthdaybuddy.ui.screens.onboarding.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.heckmannch.birthdaybuddy.R
import com.heckmannch.birthdaybuddy.ui.illustrations.ContactsIllustration
import com.heckmannch.birthdaybuddy.ui.theme.BirthdayBuddyTheme
import com.heckmannch.birthdaybuddy.ui.theme.OnboardingIllustrationCircleSize
import com.heckmannch.birthdaybuddy.ui.theme.OnboardingIllustrationHeight
import com.heckmannch.birthdaybuddy.ui.theme.OnboardingIllustrationHeightSmall
import com.heckmannch.birthdaybuddy.ui.theme.SearchBarHeight

/**
 * Onboarding page prompting the user for contacts permission (`READ_CONTACTS`).
 *
 * Displays the granted status badge once permission is available or a primary action button
 * to trigger the system permission dialog. Because contact access is controlled solely by the
 * Android runtime permission (with no separate persisted toggle), no synthetic switch is shown.
 *
 * @param isGranted Whether contacts permission is currently granted.
 * @param onGrant Callback invoked when the user taps the permission request button.
 */
@Composable
fun ContactsPage(
    isGranted: Boolean,
    onGrant: () -> Unit,
) {
    OnboardingPageTemplate(
        illustration = { modifier ->
            AnimatedContent(
                targetState = isGranted,
                modifier = modifier,
                transitionSpec = {
                    (fadeIn() + scaleIn()).togetherWith(fadeOut() + scaleOut())
                },
                label = "contacts_illustration"
            ) { granted ->
                if (granted) {
                    Box(
                        modifier = Modifier.size(OnboardingIllustrationHeight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(OnboardingIllustrationCircleSize),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                } else {
                    ContactsIllustration(
                        modifier = Modifier.size(OnboardingIllustrationHeightSmall)
                    )
                }
            }
        },
        title = stringResource(R.string.onboarding_contacts_title),
        description = stringResource(R.string.onboarding_contacts_desc),
        settingsCard = if (isGranted) {
            {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_contacts_granted),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            null
        },
        actionButton = if (!isGranted) {
            {
                Button(
                    onClick = onGrant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(SearchBarHeight)
                ) {
                    Text(stringResource(R.string.onboarding_contacts_btn))
                }
            }
        } else {
            null
        }
    )
}

@Preview(showSystemUi = true)
@Composable
private fun ContactsPagePreview() {
    BirthdayBuddyTheme {
        ContactsPage(
            isGranted = false,
            onGrant = {}
        )
    }
}

@Preview(showSystemUi = true)
@Composable
private fun ContactsPageGrantedPreview() {
    BirthdayBuddyTheme {
        ContactsPage(
            isGranted = true,
            onGrant = {}
        )
    }
}

