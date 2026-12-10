package app.primer.feature.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private data class OnboardingStep(
    val title: String,
    val body: String,
)

private val onboardingSteps = listOf(
    OnboardingStep(
        title = "Welcome to Primer",
        body = "Primer helps you turn the intentions you set the night before into a calm, practical start to your day.",
    ),
    OnboardingStep(
        title = "A gentle reminder",
        body = "You choose a wake window and a first action. Primer can bring that action back to your attention when you begin using your phone. It is a helpful nudge, not a guaranteed wake-up alarm.",
    ),
    OnboardingStep(
        title = "Private by default",
        body = "Your routines and plans stay on this device. No account is required, and scheduled reminders work without extra access.",
    ),
)

@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    var stepIndex by rememberSaveable { mutableIntStateOf(0) }
    val step = onboardingSteps[stepIndex]
    val isLastStep = stepIndex == onboardingSteps.lastIndex

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onFinish) {
                    Text("Skip")
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = step.title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = step.body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (stepIndex > 0) {
                    OutlinedButton(
                        onClick = { stepIndex -= 1 },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Back")
                    }
                }
                Button(
                    onClick = {
                        if (isLastStep) {
                            onFinish()
                        } else {
                            stepIndex += 1
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(if (isLastStep) "Open Primer" else "Next")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${stepIndex + 1} of ${onboardingSteps.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
