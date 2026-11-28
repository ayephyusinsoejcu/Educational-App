package au.edu.jcu.assessment.studyflow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import au.edu.jcu.assessment.studyflow.di.AppContainer
import au.edu.jcu.assessment.studyflow.ui.StudyFlowApp

class MainActivity : ComponentActivity() {

    private val container: AppContainer
        get() = (application as StudyFlowApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { StudyFlowApp(container) }
    }

    override fun onStop() {
        super.onStop()
        // Music never keeps playing unexpectedly after the student leaves the app.
        container.lofiPlayerController.onAppBackgrounded()
    }
}
