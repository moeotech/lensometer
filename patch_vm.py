import re

with open('/app/applet/app/src/main/java/com/example/ui/viewmodels/ViewModels.kt', 'r') as f:
    content = f.read()

# Add _opticalSetup to DisplacementExperimentViewModel
setup_code = """
    private val _opticalSetup = MutableStateFlow(OpticalSetup())
    val opticalSetup: StateFlow<OpticalSetup> = _opticalSetup.asStateFlow()
"""

# Find DisplacementExperimentViewModel
content = content.replace(
    'class DisplacementExperimentViewModel(application: Application) : AndroidViewModel(application) {',
    'class DisplacementExperimentViewModel(application: Application) : AndroidViewModel(application) {\n' + setup_code
)

with open('/app/applet/app/src/main/java/com/example/ui/viewmodels/ViewModels.kt', 'w') as f:
    f.write(content)
