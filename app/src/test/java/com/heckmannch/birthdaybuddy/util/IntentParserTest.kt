package com.heckmannch.birthdaybuddy.util

import android.content.Intent
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.domain.util.NO_YEAR_MARKER
import com.heckmannch.birthdaybuddy.ui.navigation.AppAction
import io.mockk.every
import io.mockk.mockk
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class IntentParserTest {

    @Before
    fun setUp() {
        IntentParser.resetTokensForTesting()
    }

    @After
    fun tearDown() {
        IntentParser.resetTokensForTesting()
    }

    private fun mockAppFnIntent(
        contactId: String,
        year: Int? = 1995,
        month: Int = 7,
        day: Int = 15,
        token: String? = null,
        includeOtherAction: Boolean = false,
    ): Intent {
        val intent = mockk<Intent>()
        every { intent.hasExtra(IntentExtras.NAVIGATE_TO_NOTIFICATIONS) } returns false
        every { intent.hasExtra(IntentExtras.APPFN_CONTACT_ID) } returns true
        every { intent.getStringExtra(IntentExtras.APPFN_CONTACT_ID) } returns contactId
        if (token != null) {
            every { intent.hasExtra(IntentExtras.APPFN_LAUNCH_TOKEN) } returns true
            every { intent.getStringExtra(IntentExtras.APPFN_LAUNCH_TOKEN) } returns token
        } else {
            every { intent.hasExtra(IntentExtras.APPFN_LAUNCH_TOKEN) } returns false
        }
        every { intent.hasExtra(IntentExtras.APPFN_BIRTHDAY_YEAR) } returns true
        every {
            intent.getIntExtra(IntentExtras.APPFN_BIRTHDAY_YEAR, NO_YEAR_MARKER)
        } returns (year ?: NO_YEAR_MARKER)
        every { intent.hasExtra(IntentExtras.APPFN_BIRTHDAY_MONTH) } returns true
        every { intent.getIntExtra(IntentExtras.APPFN_BIRTHDAY_MONTH, -1) } returns month
        every { intent.hasExtra(IntentExtras.APPFN_BIRTHDAY_DAY) } returns true
        every { intent.getIntExtra(IntentExtras.APPFN_BIRTHDAY_DAY, -1) } returns day
        every { intent.hasExtra(IntentExtras.OPEN_SEARCH) } returns includeOtherAction
        if (includeOtherAction) {
            every { intent.getBooleanExtra(IntentExtras.OPEN_SEARCH, false) } returns true
        }
        return intent
    }

    @Test
    fun `parse returns null when intent is null`() {
        val result = IntentParser.parse(null)
        assertThat(result).isNull()
    }

    @Test
    fun `parse returns NavigateToNotifications when extra is present and true`() {
        val intent = mockk<Intent>()
        every { intent.hasExtra(IntentExtras.NAVIGATE_TO_NOTIFICATIONS) } returns true
        every { intent.getBooleanExtra(IntentExtras.NAVIGATE_TO_NOTIFICATIONS, false) } returns true

        val result = IntentParser.parse(intent)
        assertThat(result).isEqualTo(AppAction.NavigateToNotifications)
    }

    @Test
    fun `parse returns OpenBirthdayPicker with full date when appfn extras and valid token are provided`() {
        val token = IntentParser.issueAppFunctionToken(
            contactId = "contact_lookup_42",
            year = 1995,
            month = 7,
            day = 15,
        )
        val intent = mockAppFnIntent(
            contactId = "contact_lookup_42",
            year = 1995,
            month = 7,
            day = 15,
            token = token,
        )

        val result = IntentParser.parse(intent)
        assertThat(result).isInstanceOf(AppAction.OpenBirthdayPicker::class.java)

        val pickerAction = result as AppAction.OpenBirthdayPicker
        assertThat(pickerAction.contactLookupKey).isEqualTo("contact_lookup_42")
        assertThat(pickerAction.year).isEqualTo(1995)
        assertThat(pickerAction.month).isEqualTo(7)
        assertThat(pickerAction.day).isEqualTo(15)
    }

    @Test
    fun `parse returns OpenBirthdayPicker with null year when NO_YEAR_MARKER and valid token are used`() {
        val token = IntentParser.issueAppFunctionToken(
            contactId = "contact_lookup_42",
            year = null,
            month = 12,
            day = 31,
        )
        val intent = mockAppFnIntent(
            contactId = "contact_lookup_42",
            year = null,
            month = 12,
            day = 31,
            token = token,
        )

        val result = IntentParser.parse(intent)
        assertThat(result).isInstanceOf(AppAction.OpenBirthdayPicker::class.java)

        val pickerAction = result as AppAction.OpenBirthdayPicker
        assertThat(pickerAction.contactLookupKey).isEqualTo("contact_lookup_42")
        assertThat(pickerAction.year).isNull()
        assertThat(pickerAction.month).isEqualTo(12)
        assertThat(pickerAction.day).isEqualTo(31)
    }

    @Test
    fun `parse returns null for spoofed appfn intent without launch token`() {
        val intent = mockAppFnIntent(
            contactId = "1",
            year = 1990,
            month = 5,
            day = 10,
            token = null,
            includeOtherAction = true,
        )

        val result = IntentParser.parse(intent)
        assertThat(result).isNull()
    }

    @Test
    fun `parse returns null for spoofed appfn intent with forged token`() {
        val intent = mockAppFnIntent(
            contactId = "1",
            year = 1990,
            month = 5,
            day = 10,
            token = "forged-external-token",
        )

        val result = IntentParser.parse(intent)
        assertThat(result).isNull()
    }

    @Test
    fun `parse returns null for spoofed appfn intent with blank token`() {
        val intent = mockAppFnIntent(
            contactId = "1",
            year = 1990,
            month = 5,
            day = 10,
            token = "   ",
        )

        val result = IntentParser.parse(intent)
        assertThat(result).isNull()
    }

    @Test
    fun `parse consumes appfn launch token so replay returns null`() {
        val token = IntentParser.issueAppFunctionToken(
            contactId = "contact_lookup_42",
            year = 1995,
            month = 7,
            day = 15,
        )
        val intent = mockAppFnIntent(
            contactId = "contact_lookup_42",
            year = 1995,
            month = 7,
            day = 15,
            token = token,
        )

        val firstResult = IntentParser.parse(intent)
        val secondResult = IntentParser.parse(intent)

        assertThat(firstResult).isInstanceOf(AppAction.OpenBirthdayPicker::class.java)
        assertThat(secondResult).isNull()
    }

    @Test
    fun `parse returns null when appfn contact id does not match token binding`() {
        val token = IntentParser.issueAppFunctionToken(
            contactId = "contact_lookup_42",
            year = 1995,
            month = 7,
            day = 15,
        )
        val tamperedIntent = mockAppFnIntent(
            contactId = "other_contact_99",
            year = 1995,
            month = 7,
            day = 15,
            token = token,
        )

        assertThat(IntentParser.parse(tamperedIntent)).isNull()
    }

    @Test
    fun `parse returns null when appfn birthday payload does not match token binding`() {
        val token = IntentParser.issueAppFunctionToken(
            contactId = "contact_lookup_42",
            year = 1995,
            month = 7,
            day = 15,
        )
        val tamperedIntent = mockAppFnIntent(
            contactId = "contact_lookup_42",
            year = 2001,
            month = 7,
            day = 15,
            token = token,
        )

        assertThat(IntentParser.parse(tamperedIntent)).isNull()
    }

    @Test
    fun `parse returns null when appfn launch token has expired`() {
        var nowNanos = 1_000_000_000L
        IntentParser.nanoTimeProvider = { nowNanos }

        val token = IntentParser.issueAppFunctionToken(
            contactId = "contact_lookup_42",
            year = 1995,
            month = 7,
            day = 15,
        )

        nowNanos += TimeUnit.MILLISECONDS.toNanos(IntentParser.TOKEN_TTL_MS)

        val intent = mockAppFnIntent(
            contactId = "contact_lookup_42",
            year = 1995,
            month = 7,
            day = 15,
            token = token,
        )

        assertThat(IntentParser.parse(intent)).isNull()
    }

    @Test
    fun `issueAppFunctionToken evicts oldest token when max capacity is exceeded`() {
        val firstToken = IntentParser.issueAppFunctionToken(
            contactId = "contact_0",
            year = 1990,
            month = 1,
            day = 1,
        )

        var latestToken = firstToken
        for (i in 1..IntentParser.MAX_ACTIVE_TOKENS) {
            latestToken = IntentParser.issueAppFunctionToken(
                contactId = "contact_$i",
                year = 1990,
                month = 1,
                day = 1,
            )
        }

        val evictedIntent = mockAppFnIntent(
            contactId = "contact_0",
            year = 1990,
            month = 1,
            day = 1,
            token = firstToken,
        )
        val latestIntent = mockAppFnIntent(
            contactId = "contact_${IntentParser.MAX_ACTIVE_TOKENS}",
            year = 1990,
            month = 1,
            day = 1,
            token = latestToken,
        )

        assertThat(IntentParser.parse(evictedIntent)).isNull()
        assertThat(IntentParser.parse(latestIntent)).isEqualTo(
            AppAction.OpenBirthdayPicker(
                contactLookupKey = "contact_${IntentParser.MAX_ACTIVE_TOKENS}",
                year = 1990,
                month = 1,
                day = 1,
            )
        )
    }

    @Test
    fun `parse returns OpenSearch when extra is present and true`() {
        val intent = mockk<Intent>()
        every { intent.hasExtra(IntentExtras.NAVIGATE_TO_NOTIFICATIONS) } returns false
        every { intent.hasExtra(IntentExtras.APPFN_CONTACT_ID) } returns false
        every { intent.hasExtra(IntentExtras.OPEN_SEARCH) } returns true
        every { intent.getBooleanExtra(IntentExtras.OPEN_SEARCH, false) } returns true

        val result = IntentParser.parse(intent)
        assertThat(result).isEqualTo(AppAction.OpenSearch)
    }

    @Test
    fun `parse returns ScrollToTop when extra is present and true`() {
        val intent = mockk<Intent>()
        every { intent.hasExtra(IntentExtras.NAVIGATE_TO_NOTIFICATIONS) } returns false
        every { intent.hasExtra(IntentExtras.APPFN_CONTACT_ID) } returns false
        every { intent.hasExtra(IntentExtras.OPEN_SEARCH) } returns false
        every { intent.hasExtra(IntentExtras.SCROLL_TO_TOP) } returns true
        every { intent.getBooleanExtra(IntentExtras.SCROLL_TO_TOP, false) } returns true

        val result = IntentParser.parse(intent)
        assertThat(result).isEqualTo(AppAction.ScrollToTop)
    }

    @Test
    fun `parse returns OpenAddContact when extra is present and true`() {
        val intent = mockk<Intent>()
        every { intent.hasExtra(IntentExtras.NAVIGATE_TO_NOTIFICATIONS) } returns false
        every { intent.hasExtra(IntentExtras.APPFN_CONTACT_ID) } returns false
        every { intent.hasExtra(IntentExtras.OPEN_SEARCH) } returns false
        every { intent.hasExtra(IntentExtras.SCROLL_TO_TOP) } returns false
        every { intent.hasExtra(IntentExtras.OPEN_ADD_CONTACT) } returns true
        every { intent.getBooleanExtra(IntentExtras.OPEN_ADD_CONTACT, false) } returns true

        val result = IntentParser.parse(intent)
        assertThat(result).isEqualTo(AppAction.OpenAddContact)
    }

    @Test
    fun `parse returns null when intent has no recognized extras`() {
        val intent = mockk<Intent>()
        every { intent.hasExtra(any()) } returns false

        val result = IntentParser.parse(intent)
        assertThat(result).isNull()
    }
}
