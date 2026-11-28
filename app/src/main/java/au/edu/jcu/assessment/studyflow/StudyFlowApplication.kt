package au.edu.jcu.assessment.studyflow

import android.app.Application
import au.edu.jcu.assessment.studyflow.di.AppContainer
import au.edu.jcu.assessment.studyflow.di.DefaultAppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Creates the dependency container once, when the process starts. */
class StudyFlowApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
        // Insert the academic calendar into Room the first time the app runs (does nothing afterwards).
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            container.calendarRepository.ensureSeeded()
        }
    }
}
