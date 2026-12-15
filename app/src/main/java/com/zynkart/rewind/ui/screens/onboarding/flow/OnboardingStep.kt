package com.zynkart.rewind.ui.screens.onboarding.flow

sealed interface OnboardingStep {
    val id: String

    data object Welcome : OnboardingStep {
        override val id = "welcome"
    }

    data object Access : OnboardingStep {
        override val id = "access"
    }

    data object TestIt : OnboardingStep {
        override val id = "test"
    }

    data object PickApps : OnboardingStep {
        override val id = "apps"
    }

    data class ConnectMedia(val appKey: String) : OnboardingStep {
        override val id = "media:$appKey"
    }

    data object KeepRunning : OnboardingStep {
        override val id = "battery"
    }

    data object Done : OnboardingStep {
        override val id = "done"
    }
}
