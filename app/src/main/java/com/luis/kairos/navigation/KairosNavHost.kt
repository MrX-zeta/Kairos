package com.luis.kairos.navigation

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.luis.kairos.AppContainer
import com.luis.kairos.R
import com.luis.kairos.core.data.DeviceClock
import com.luis.kairos.core.data.Note
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectNotebook
import com.luis.kairos.core.designsystem.FabClearance
import com.luis.kairos.core.designsystem.KairosFab
import com.luis.kairos.core.designsystem.KairosMotion
import com.luis.kairos.core.designsystem.KairosSnackbar
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.LocalArrival
import com.luis.kairos.core.designsystem.ViewShift
import com.luis.kairos.core.google.GoogleResult
import com.luis.kairos.core.google.GoogleState
import com.luis.kairos.core.google.GoogleStatus
import com.luis.kairos.core.notebook.freeSource
import com.luis.kairos.core.notebook.notebookUrl
import com.luis.kairos.core.reminders.ACTION_CLASSROOM
import com.luis.kairos.core.reminders.ACTION_EXAMS
import com.luis.kairos.core.reminders.ACTION_NOTEBOOK
import com.luis.kairos.core.reminders.ACTION_NOTES
import com.luis.kairos.core.reminders.ACTION_PLAN
import com.luis.kairos.core.reminders.ACTION_SESSION
import com.luis.kairos.core.reminders.EXTRA_SUBJECT_ID
import com.luis.kairos.core.timer.TimerStatus
import com.luis.kairos.feature.exams.ExamFormScreen
import com.luis.kairos.feature.exams.ExamFormViewModel
import com.luis.kairos.feature.exams.ExamsTab
import com.luis.kairos.feature.exams.ExamsViewModel
import com.luis.kairos.feature.exams.PreviousExamsScreen
import com.luis.kairos.feature.home.HomeScreen
import com.luis.kairos.feature.home.HomeViewModel
import com.luis.kairos.feature.notes.AllNotesScreen
import com.luis.kairos.feature.notes.AllNotesViewModel
import com.luis.kairos.feature.notes.NewNotesForm
import com.luis.kairos.feature.notes.NewNotesViewModel
import com.luis.kairos.feature.notes.NotesScreen
import com.luis.kairos.feature.notes.NotesViewModel
import com.luis.kairos.feature.notes.PhotoScreen
import com.luis.kairos.feature.notes.PhotoViewModel
import com.luis.kairos.feature.notes.ReadyScreen
import com.luis.kairos.feature.notes.ReadyViewModel
import com.luis.kairos.feature.notes.StudyScreen
import com.luis.kairos.feature.notes.StudyStart
import com.luis.kairos.feature.notes.StudyViewModel
import com.luis.kairos.feature.search.SearchScreen
import com.luis.kairos.feature.search.SearchViewModel
import com.luis.kairos.feature.sessions.SessionFormScreen
import com.luis.kairos.feature.sessions.SessionFormViewModel
import com.luis.kairos.feature.sessions.SessionsScreen
import com.luis.kairos.feature.sessions.SessionsTab
import com.luis.kairos.feature.sessions.SessionsViewModel
import com.luis.kairos.feature.sessions.SubjectFormScreen
import com.luis.kairos.feature.sessions.SubjectFormViewModel
import com.luis.kairos.feature.settings.AppearanceScreen
import com.luis.kairos.feature.settings.ClassroomScreen
import com.luis.kairos.feature.settings.ClassroomViewModel
import com.luis.kairos.feature.settings.CoursesScreen
import com.luis.kairos.feature.settings.CoursesViewModel
import com.luis.kairos.feature.settings.LanguageScreen
import com.luis.kairos.feature.settings.NotebookScreen
import com.luis.kairos.feature.settings.NotebookViewModel
import com.luis.kairos.feature.settings.SettingsScreen
import com.luis.kairos.feature.settings.SettingsViewModel
import com.luis.kairos.feature.stats.StatsScreen
import com.luis.kairos.feature.stats.StatsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val SETTINGS = "settings"
private const val APPEARANCE = "settings/appearance"
private const val LANGUAGE = "settings/language"
private const val CLASSROOM = "settings/classroom"
private const val NOTEBOOK = "settings/notebook"
private const val COURSES = "settings/classroom/courses"
private const val SEARCH = "search"
private const val PREVIOUS_EXAMS = "exams/previous"

/** El mismo formulario crea y edita: sin `id`, lo que se guarda es nuevo. */
private const val ID = "id"
private const val SUBJECT_FORM = "subjects/form"
private const val EXAM_FORM = "exams/form"

/** Uno nuevo, con la materia ya puesta. */
private const val SUBJECT_EXAM_FORM = "exams/subject/{$ID}"
private const val SUGGESTION = "suggestion"
private const val SUGGESTION_FORM = "exams/suggestion"
private const val SESSION_FORM = "planned-sessions/form"
private const val WITH_ID = "?$ID={$ID}"

/** Con el `id` de la materia, y el de la foto en la segunda. */
private const val SUBJECT_NOTES = "notes/subject"
private const val PHOTO = "notes/photo"
private const val READY = "notes/ready"

/** «Preparar repaso»: de qué materia, 0 si llega de otra app; si lo que se agrega es de una clase o el temario, y cómo empieza. */
private const val KIND = "kind"
private const val START = "start"
private const val STUDY = "notes/study/{$ID}/{$KIND}/{$START}"

/** Las que entran desde el final. Las demás suben. */
internal val Details = setOf(SETTINGS, APPEARANCE, LANGUAGE, CLASSROOM, NOTEBOOK, PREVIOUS_EXAMS, SUBJECT_NOTES + WITH_ID)

/** Las pantallas, la barra inferior y lo que va encima: el botón de agregar y los avisos. */
@Composable
fun KairosNavHost(
    container: AppContainer,
    settings: Settings,
    opened: Intent?,
    onOpened: () -> Unit,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val entry by navController.currentBackStackEntryAsState()
    // En el primer cuadro todavía no hay destino: sin esto, la barra aparecería tarde o, al girar, en otro lugar.
    var route by rememberSaveable { mutableStateOf<String?>(TopDestination.HOME.route) }
    // Con el gesto de volver, el destino se asoma antes de llegar y su barra también.
    val peek = remember { mutableStateOf<TopDestination?>(null) }
    entry?.destination?.route?.let {
        // Al salir de un destino, la barra se va en el mismo cuadro.
        if (it != route) peek.value = null
        route = it
    }
    val top = TopDestination.entries.find { it.route == route } ?: peek.value
    // El mapa de calor se enciende cada vez que se entra, no al girar.
    var lit by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(entry) { if (entry != null && route != TopDestination.STATS.route) lit = false }
    // Cuántas veces se ha entrado a cada destino desde la barra o un aviso. Volver con el gesto no cuenta.
    val arrivals = rememberSaveable { mutableStateOf(List(TopDestination.entries.size) { 0 }) }
    val goTop = { destination: TopDestination ->
        if (route != destination.route) {
            arrivals.value = arrivals.value.mapIndexed { index, times -> if (index == destination.ordinal) times + 1 else times }
        }
        navController.openTop(destination)
    }
    val shift = with(LocalDensity.current) { ViewShift.roundToPx() }
    val enter = KairosMotion.screenEnter
    val exit = KairosMotion.screenExit
    var notice by rememberSaveable { mutableStateOf<String?>(null) }
    var failed by rememberSaveable { mutableStateOf(false) }
    var barHeight by remember { mutableIntStateOf(0) }
    val barDp = with(LocalDensity.current) { barHeight.toDp() }
    val addSubject = { navController.open(SUBJECT_FORM) }
    val addExam = { navController.open(EXAM_FORM) }
    val editSubject = { id: Long -> navController.open("$SUBJECT_FORM?$ID=$id") }
    val editExam = { id: Long -> navController.open("$EXAM_FORM?$ID=$id") }
    var sessionsTab by rememberSaveable { mutableStateOf(SessionsTab.SCHEDULE) }
    val openNotes = { subjectId: Long -> navController.open("$SUBJECT_NOTES?$ID=$subjectId") }
    val openReady = { subjectId: Long -> navController.open("$READY?$ID=$subjectId") }
    val openStudy = { subjectId: Long, kind: NoteKind, start: StudyStart ->
        navController.open(STUDY.replace("{$ID}", "$subjectId").replace("{$KIND}", kind.name).replace("{$START}", start.name))
    }
    val takePhotos = { subjectId: Long, kind: NoteKind -> openStudy(subjectId, kind, StudyStart.CAMERA) }
    val prepare = { subjectId: Long -> openStudy(subjectId, NoteKind.CLASS, StudyStart.PREPARE) }
    // Los archivos que se van a revisar: la pantalla los copia en cuanto se abre.
    var shared by remember { mutableStateOf(emptyList<Uri>()) }
    val saveNotes = { files: List<Uri>, subjectId: Long, kind: NoteKind ->
        shared = files
        openStudy(subjectId, kind, StudyStart.FILES)
    }
    // Lo que se cierra da lugar a los apuntes de su materia.
    val showNotes = { route: String, subjectId: Long ->
        navController.popBackStack(route, inclusive = true)
        // Si se cambió de materia, sus apuntes toman el lugar de los que estaban abiertos.
        if (navController.currentBackStackEntry?.arguments?.getLong(ID) != subjectId) {
            navController.popBackStack(SUBJECT_NOTES + WITH_ID, inclusive = true)
        }
        openNotes(subjectId)
    }
    val context = LocalContext.current
    val activity = LocalActivity.current
    val exams = viewModel { ExamsViewModel(container.exams, container.reminders.observeUpcoming(), container.suggestions) }
    val removed by exams.removed.collectAsStateWithLifecycle()
    val added by exams.added.collectAsStateWithLifecycle()
    val home = viewModel {
        HomeViewModel(container.timer, settings, container.settings.settings, container.subjects.overviews())
    }
    val changed by home.changed.collectAsStateWithLifecycle()
    val clearNotices = { notice = null; exams.forget(); home.forget() }
    val show = { message: String -> clearNotices(); failed = false; notice = message }
    val resources = LocalResources.current
    val showFailed = { message: String -> show(message); failed = true }
    val openOutside = { intent: Intent ->
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            showFailed(resources.getString(R.string.notes_no_app))
        }
    }
    val openNote = { note: Note ->
        if (note.type == NoteType.PHOTO) navController.open("$PHOTO?$ID=${note.id}") else openOutside(container.noteFiles.viewer(note))
    }
    val shareNotes = { subject: Subject, notes: List<Note> ->
        val titles = mutableListOf<String>()
        notes.forEach { titles += container.notebookTexts.freeSource(subject.name, it.kind, it.date, it.name, titles) }
        openOutside(container.noteFiles.share(notes, titles))
    }
    val openNotebook = { notebook: SubjectNotebook -> openOutside(Intent(Intent.ACTION_VIEW, notebookUrl(notebook.remoteId).toUri())) }
    val shareStudy = { subject: Subject, plan: Note, notes: List<Note> ->
        val (name, text) = container.notebookTexts.instructions.entries.single()
        shareNotes(subject, listOf(plan.copy(file = container.noteFiles.write(text), name = name), plan) + notes)
    }
    val scope = rememberCoroutineScope()
    val studyNow = { subjectId: Long, notebook: SubjectNotebook ->
        scope.launch {
            // Antes de salir de Kairos: después, Android puede no dejar que empiece.
            container.timer.startFocus(subjectId)
            val word = resources.getString(R.string.study_word)
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(word, word))
            openNotebook(notebook)
        }
        Unit
    }
    val showSynced: (GoogleResult<Int>) -> Unit = { result ->
        syncNotice(result)?.let {
            show(resources.getString(it))
            failed = result !is GoogleResult.Success
        }
    }
    LaunchedEffect(opened) {
        val destination = when (opened?.action) {
            ACTION_EXAMS -> TopDestination.SESSIONS.also { sessionsTab = SessionsTab.EXAMS }
            ACTION_CLASSROOM, ACTION_NOTEBOOK -> null.also {
                // Espera a que exista el grafo, como abajo.
                navController.currentBackStackEntryFlow.first()
                navController.open(if (opened.action == ACTION_NOTEBOOK) NOTEBOOK else CLASSROOM)
            }
            ACTION_NOTES, ACTION_PLAN -> null.also {
                val id = opened.getLongExtra(EXTRA_SUBJECT_ID, 0)
                navController.currentBackStackEntryFlow.first()
                // Una materia que no existe se cierra sola.
                if (opened.action == ACTION_PLAN) openReady(id) else openNotes(id)
            }
            Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE -> null.also {
                val files = opened.sharedFiles()
                navController.currentBackStackEntryFlow.first()
                if (files.isNotEmpty()) saveNotes(files, 0, NoteKind.CLASS)
            }
            ACTION_SESSION -> {
                // La actividad es pública: otra app también puede mandar esto, así que la materia debe existir.
                val id = opened.getLongExtra(EXTRA_SUBJECT_ID, 0)
                if (container.subjects.subjects.first().any { it.id == id }) container.timer.suggestSubject(id)
                TopDestination.HOME
            }
            else -> null
        }
        if (destination != null) {
            // Al abrir la app desde el aviso, el grafo todavía no existe.
            val current = navController.currentBackStackEntryFlow.first().destination.route
            // Un formulario a medias queda debajo y sigue ahí al volver.
            if (TopDestination.entries.any { it.route == current }) {
                goTop(destination)
            } else {
                navController.open(destination.route)
            }
        }
        onOpened()
    }
    val classroom by container.classroom.state.collectAsStateWithLifecycle(GoogleState())
    val notebook by container.notebook.state.collectAsStateWithLifecycle(GoogleState())
    val connected = classroom.status == GoogleStatus.CONNECTED
    val timer by container.timer.state.collectAsStateWithLifecycle()
    val keepScreenOn = settings.keepScreenOn && timer.status == TimerStatus.RUNNING
    Box(if (keepScreenOn) modifier.keepScreenOn() else modifier) {
        Scaffold(
            bottomBar = {
                AnimatedVisibility(top != null, enter = enter, exit = exit) {
                    KairosBottomBar(top, onSelect = goTop, Modifier.onSizeChanged { barHeight = it.height })
                }
            },
            contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        ) { padding ->
            // Leídos dentro de cada destino: si cambian, el grafo no se vuelve a crear.
            // La barra se va, pero su hueco se queda: así nada salta al salir ni al volver.
            val barPadding by rememberUpdatedState(PaddingValues(top = padding.calculateTopPadding(), bottom = maxOf(barDp, padding.calculateBottomPadding())))
            val currentSettings by rememberUpdatedState(settings)
            NavHost(
                navController,
                startDestination = TopDestination.HOME.route,
                enterTransition = { opening(shift) },
                exitTransition = { covered(shift) },
                popEnterTransition = { uncovered(shift) },
                popExitTransition = { closing(shift) },
                predictivePopEnterTransition = { uncovered(shift) },
                predictivePopExitTransition = { closing(shift, followsFinger = true) },
            ) {
                top(TopDestination.HOME, peek, arrivals) {
                    HomeScreen(
                        home,
                        onSelectSubject = { clearNotices(); home.selectSubject(it) },
                        onSettings = { navController.open(SETTINGS) },
                        onAddSubject = addSubject,
                        Modifier.padding(barPadding),
                    )
                }
                top(TopDestination.SESSIONS, peek, arrivals) {
                    SessionsScreen(
                        viewModel { SessionsViewModel(container.subjects.subjects, container.plannedSessions, DeviceClock, { container.classroomSync.sync(byHand = true) }) },
                        sessionsTab,
                        onSelectTab = { sessionsTab = it },
                        onSearch = { navController.open(SEARCH) },
                        onAddSubject = addSubject,
                        onEditSubject = editSubject,
                        onEditSession = { navController.open("$SESSION_FORM?$ID=$it") },
                        exams = {
                            ExamsTab(
                                exams,
                                addExam,
                                editExam,
                                onEditSuggestion = { navController.open("$SUGGESTION_FORM/${Uri.encode(it)}") },
                                onPrevious = { navController.open(PREVIOUS_EXAMS) },
                            )
                        },
                        onClassroom = if (connected) ({ navController.open(CLASSROOM) }) else null,
                        canSync = connected && classroom.detectExams,
                        onSynced = showSynced,
                        Modifier.padding(barPadding),
                    )
                }
                top(TopDestination.NOTES, peek, arrivals) {
                    AllNotesScreen(
                        viewModel { AllNotesViewModel(container.subjects.subjects, container.exams.upcoming(), container.notes.counts(), DeviceClock) },
                        addSubject,
                        openNotes,
                        onCamera = { takePhotos(it, NoteKind.CLASS) },
                        onFiles = { files, id -> saveNotes(files, id, NoteKind.CLASS) },
                        prepare,
                        onNotice = showFailed,
                        Modifier.padding(barPadding),
                    )
                }
                top(TopDestination.STATS, peek, arrivals) {
                    StatsScreen(
                        viewModel { StatsViewModel(container.sessionLog, DeviceClock) },
                        Modifier.padding(barPadding),
                        lit,
                        onLit = { lit = true },
                    )
                }
                form(SUBJECT_FORM, navController) { id, close ->
                    SubjectFormScreen(
                        viewModel { SubjectFormViewModel(id, createSavedStateHandle(), container.subjects) },
                        onClose = close,
                        onDone = { message -> show(message); close() },
                        Modifier.safeDrawingPadding(),
                    )
                }
                form(EXAM_FORM, navController) { id, close ->
                    ExamFormScreen(
                        viewModel {
                            ExamFormViewModel(
                                id,
                                createSavedStateHandle(),
                                container.exams,
                                container.subjects.subjects,
                                container.settings.settings,
                                DeviceClock,
                            )
                        },
                        addSubject,
                        onClose = close,
                        onDone = { message -> show(message); close() },
                        Modifier.safeDrawingPadding(),
                    )
                }
                over(SUBJECT_EXAM_FORM) { entry ->
                    val close = { navController.popBackStack(SUBJECT_EXAM_FORM, inclusive = true) }
                    ExamFormScreen(
                        viewModel {
                            ExamFormViewModel(
                                0,
                                createSavedStateHandle(),
                                container.exams,
                                container.subjects.subjects,
                                container.settings.settings,
                                DeviceClock,
                                subjectId = entry.subjectId,
                            )
                        },
                        addSubject,
                        onClose = { close() },
                        onDone = { message -> show(message); close() },
                        Modifier.safeDrawingPadding(),
                    )
                }
                over("$SUGGESTION_FORM/{$SUGGESTION}") { entry ->
                    val close = { navController.popBackStack("$SUGGESTION_FORM/{$SUGGESTION}", inclusive = true) }
                    ExamFormScreen(
                        viewModel {
                            ExamFormViewModel(
                                0,
                                createSavedStateHandle(),
                                container.exams,
                                container.subjects.subjects,
                                container.settings.settings,
                                DeviceClock,
                                entry.arguments?.getString(SUGGESTION),
                                container.suggestions,
                            )
                        },
                        addSubject,
                        onClose = { close() },
                        onDone = { message -> show(message); close() },
                        Modifier.safeDrawingPadding(),
                    )
                }
                form(SESSION_FORM, navController) { id, close ->
                    SessionFormScreen(
                        viewModel {
                            SessionFormViewModel(
                                id,
                                createSavedStateHandle(),
                                container.plannedSessions,
                                container.subjects.subjects,
                                container.settings.settings,
                                DeviceClock,
                            )
                        },
                        addSubject,
                        onClose = close,
                        onDone = { message -> show(message); close() },
                        Modifier.safeDrawingPadding(),
                    )
                }
                form(SUBJECT_NOTES, navController) { id, close ->
                    NotesScreen(
                        viewModel {
                            NotesViewModel(
                                id,
                                container.subjects.subjects,
                                container.notes,
                                DeviceClock,
                                container.notebook.state,
                                container.uploader.active,
                                container.uploader.progress,
                                container.uploads::retry,
                                container.uploads::uploadAgain,
                                container.uploader::check,
                            )
                        },
                        container.noteFiles,
                        onCamera = { takePhotos(id, it) },
                        onFiles = { files, kind -> saveNotes(files, id, kind) },
                        onOpen = openNote,
                        onOpenNotebook = openNotebook,
                        onShare = shareNotes,
                        onReconnect = { navController.open(NOTEBOOK) },
                        onPrepare = { prepare(id) },
                        onNotice = showFailed,
                        onBack = close,
                        Modifier.safeDrawingPadding(),
                    )
                }
                form(PHOTO, navController) { id, close ->
                    PhotoScreen(
                        viewModel { PhotoViewModel(id, container.notes) },
                        container.noteFiles,
                        onBack = close,
                        Modifier.safeDrawingPadding(),
                    )
                }
                over(STUDY) { entry ->
                    val start = StudyStart.entries.find { it.name == entry.arguments?.getString(START) } ?: StudyStart.PREPARE
                    StudyScreen(
                        viewModel {
                            NewNotesViewModel(
                                createSavedStateHandle(),
                                container.noteFiles,
                                container.notes,
                                container.subjects.subjects,
                                DeviceClock,
                                NewNotesForm(entry.subjectId, kind = entry.kind),
                                step = if (start == StudyStart.PREPARE) 1 else 0,
                                if (start == StudyStart.FILES) shared else emptyList(),
                            )
                        },
                        start,
                        container.noteFiles,
                        study = { id ->
                            viewModel(key = "study-$id") {
                                StudyViewModel(
                                    id,
                                    createSavedStateHandle(),
                                    container.subjects.subjects,
                                    container.exams,
                                    container.notes,
                                    container.study,
                                    container.settings.settings,
                                    DeviceClock,
                                    container.scope,
                                    container.notebookTexts::plan,
                                )
                            }
                        },
                        addSubject,
                        onAddExam = { id -> navController.open(SUBJECT_EXAM_FORM.replace("{$ID}", "$id")) },
                        editExam,
                        onSchedule = exams::schedule,
                        onNotice = showFailed,
                        onSaved = { id -> showNotes(STUDY, id) },
                        onReady = { id ->
                            navController.popBackStack(STUDY, inclusive = true)
                            openReady(id)
                        },
                        // Lo que llegó de otra app vuelve a ella.
                        onClose = { if (entry.subjectId == null) activity?.finish() else navController.popBackStack(STUDY, inclusive = true) },
                        Modifier.safeDrawingPadding(),
                    )
                }
                form(READY, navController) { id, _ ->
                    ReadyScreen(
                        viewModel {
                            ReadyViewModel(
                                id,
                                container.subjects.subjects,
                                container.notes,
                                container.notebook.state,
                                container.uploader.active,
                                container.study.session(id),
                                DeviceClock,
                                container.uploads::retry,
                            )
                        },
                        onStudy = studyNow,
                        onOpenNotebook = openNotebook,
                        onOpenReminder = { navController.open("$SESSION_FORM?$ID=$it") },
                        onConnect = { navController.open(NOTEBOOK) },
                        onShare = shareStudy,
                        onClose = { showNotes(READY + WITH_ID, id) },
                        Modifier.safeDrawingPadding(),
                    )
                }
                over(PREVIOUS_EXAMS) {
                    PreviousExamsScreen(
                        exams,
                        onBack = { navController.popBackStack(PREVIOUS_EXAMS, inclusive = true) },
                        onNotice = show,
                        Modifier.safeDrawingPadding(),
                    )
                }
                over(SEARCH) {
                    SearchScreen(
                        viewModel { SearchViewModel(createSavedStateHandle(), container.search) },
                        onOpenSubject = editSubject,
                        onOpenExam = editExam,
                        onBack = { navController.popBackStack(SEARCH, inclusive = true) },
                        Modifier.safeDrawingPadding(),
                    )
                }
                over(SETTINGS) {
                    SettingsScreen(
                        viewModel { SettingsViewModel(currentSettings, container.settings, container.timer) },
                        classroom.status,
                        notebook.status,
                        onAppearance = { navController.open(APPEARANCE) },
                        onLanguage = { navController.open(LANGUAGE) },
                        onClassroom = { navController.open(CLASSROOM) },
                        onNotebook = { navController.open(NOTEBOOK) },
                        onBack = { navController.popBackStack(SETTINGS, inclusive = true) },
                        Modifier.safeDrawingPadding(),
                    )
                }
                over(CLASSROOM) {
                    ClassroomScreen(
                        viewModel { ClassroomViewModel(container.classroom, container.classroomSync) },
                        onChooseCourses = { navController.open(COURSES) },
                        onAddExam = addExam,
                        onBack = { navController.popBackStack(CLASSROOM, inclusive = true) },
                        Modifier.safeDrawingPadding(),
                    )
                }
                over(NOTEBOOK) {
                    NotebookScreen(
                        viewModel { NotebookViewModel(container.notebook, container.uploader.unsent, container.uploader.active, container.uploads::retry) },
                        onBack = { navController.popBackStack(NOTEBOOK, inclusive = true) },
                        Modifier.safeDrawingPadding(),
                    )
                }
                over(COURSES) {
                    val close = { navController.popBackStack(COURSES, inclusive = true) }
                    CoursesScreen(
                        viewModel {
                            CoursesViewModel(createSavedStateHandle(), container.classroom, container.subjects) {
                                container.scope.launch(Dispatchers.Main) {
                                    val result = container.classroomSync.sync(byHand = true)
                                    // Nadie pidió buscar: solo se dice si hubo algo.
                                    if (result is GoogleResult.Success && result.value > 0) showSynced(result)
                                }
                            }
                        },
                        onClose = { close() },
                        onDone = { message -> show(message); close() },
                        Modifier.safeDrawingPadding(),
                    )
                }
                over(APPEARANCE) {
                    AppearanceScreen(
                        viewModel { SettingsViewModel(currentSettings, container.settings, container.timer) },
                        onBack = { navController.popBackStack(APPEARANCE, inclusive = true) },
                        Modifier.safeDrawingPadding(),
                    )
                }
                over(LANGUAGE) {
                    LanguageScreen(
                        onBack = { navController.popBackStack(LANGUAGE, inclusive = true) },
                        Modifier.safeDrawingPadding(),
                    )
                }
            }
        }
        val sessions = top == TopDestination.SESSIONS
        AnimatedVisibility(sessions, enter = enter, exit = exit) {
            KairosFab(
                onAddSession = { navController.open(SESSION_FORM) },
                onAddExam = addExam,
                onAddSubject = addSubject,
                bottomPadding = barDp,
            )
        }
        // Con un aviso a la vista, al cambiar de destino sube o baja sin saltar.
        val lift = animateDpAsState(if (sessions) FabClearance else KairosTheme.spacing.screenMargin, KairosMotion.travel())
        KairosSnackbar(
            added?.let { stringResource(if (it.previous == null) R.string.exam_added else R.string.exam_moved, it.subject.name) }
                ?: removed?.let { stringResource(if (it.archived) R.string.exam_archived else R.string.exam_deleted, it.exam.subject.name) }
                ?: changed?.let { change ->
                    change.subject?.let { stringResource(R.string.home_subject_changed, it.name) }
                        ?: stringResource(R.string.home_subject_cleared)
                }
                ?: notice,
            onDismiss = clearNotices,
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = KairosTheme.spacing.screenMargin)
                .padding(bottom = barDp)
                .offset { IntOffset(0, -lift.value.roundToPx()) },
            action = (added ?: removed ?: changed)?.let { stringResource(R.string.snackbar_undo) },
            onAction = { if (added != null || removed != null) exams.undo() else home.undo() },
            key = added ?: removed ?: changed ?: notice,
            icon = if (failed && notice != null) R.drawable.ic_alert else R.drawable.ic_check,
        )
    }
}

/** Uno de los cuatro destinos. Avisa en [peek] mientras es la pantalla que se ve o la que se asoma. */
private fun NavGraphBuilder.top(destination: TopDestination, peek: MutableState<TopDestination?>, arrivals: State<List<Int>>, content: @Composable () -> Unit) =
    composable(destination.route) {
        if (transition.targetState == EnterExitState.Visible) {
            DisposableEffect(Unit) {
                peek.value = destination
                onDispose { if (peek.value == destination) peek.value = null }
            }
        }
        CompositionLocalProvider(LocalArrival provides arrivals.value[destination.ordinal], content = content)
    }

/** Una pantalla que se abre encima: su fondo tapa la de abajo mientras se mueve. */
private fun NavGraphBuilder.over(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable (NavBackStackEntry) -> Unit,
) = composable(route, arguments) { entry ->
    Box(
        Modifier
            .fillMaxSize()
            .background(KairosTheme.colors.background),
    ) { content(entry) }
}

/** Un formulario con `id` opcional. */
private fun NavGraphBuilder.form(
    route: String,
    navController: NavHostController,
    content: @Composable (id: Long, close: () -> Unit) -> Unit,
) = over(route + WITH_ID, listOf(navArgument(ID) { type = NavType.LongType; defaultValue = 0L })) { entry ->
    // Por su ruta y no por la de arriba: un segundo toque no cierra también la pantalla de atrás.
    content(entry.arguments?.getLong(ID) ?: 0L) { navController.popBackStack(route + WITH_ID, inclusive = true) }
}

/** La materia desde donde se abrió. Nula si llega de otra app. */
private val NavBackStackEntry.subjectId: Long? get() = arguments?.getString(ID)?.toLongOrNull()?.takeIf { it > 0 }

private val NavBackStackEntry.kind: NoteKind get() = NoteKind.entries.find { it.name == arguments?.getString(KIND) } ?: NoteKind.CLASS

/** Lo que manda «Compartir». */
private fun Intent.sharedFiles(): List<Uri> =
    IntentCompat.getParcelableArrayListExtra(this, Intent.EXTRA_STREAM, Uri::class.java)
        ?: listOfNotNull(IntentCompat.getParcelableExtra(this, Intent.EXTRA_STREAM, Uri::class.java))

/** Lo que se dice al terminar de buscar. Nulo si la cuenta se desconectó: eso ya lo avisa la notificación. */
@StringRes
private fun syncNotice(result: GoogleResult<Int>): Int? = when (result) {
    is GoogleResult.Success -> if (result.value > 0) R.string.sync_found else R.string.sync_nothing
    GoogleResult.Offline -> R.string.classroom_offline
    is GoogleResult.Unavailable -> R.string.courses_down
    GoogleResult.Unauthorized, is GoogleResult.Forbidden -> null
}

/** Dos toques seguidos no abren la pantalla dos veces. */
private fun NavHostController.open(route: String) = navigate(route) { launchSingleTop = true }

private fun NavHostController.openTop(destination: TopDestination) = navigate(destination.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
