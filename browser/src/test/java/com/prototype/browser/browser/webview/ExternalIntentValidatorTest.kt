package com.prototype.browser.browser.webview

import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalIntentValidatorTest {

    @Test
    fun blocksFileAndContentSchemesFromWebContent() {
        assertTrue(ExternalIntentValidator.validate("file:///etc/passwd") is ExternalIntentValidation.Blocked)
        assertTrue(ExternalIntentValidator.validate("content://com.android.contacts/data") is ExternalIntentValidation.Blocked)
        assertTrue(ExternalIntentValidator.validate("javascript:alert(1)") is ExternalIntentValidation.Blocked)
    }

    @Test
    fun requiresConfirmationForTelAndMailtoSchemesAndBlocksUnsafeIntents() {
        val tel = ExternalIntentValidator.validate("tel:+15551234567")
        assertTrue(tel is ExternalIntentValidation.AllowedWithConfirm)
        val mail = ExternalIntentValidator.validate("mailto:hello@example.org")
        assertTrue(mail is ExternalIntentValidation.AllowedWithConfirm)
        val unsafeIntent = ExternalIntentValidator.validate("intent://host#Intent;scheme=file;end")
        assertTrue(unsafeIntent is ExternalIntentValidation.Blocked)
    }
}
