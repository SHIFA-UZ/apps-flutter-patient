package shifa.uz.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.comingSoon
import shifa.uz.data.analytics.Analytics
import shifa.uz.data.analytics.AnalyticsEvent
import shifa.uz.data.model.Appointment
import shifa.uz.data.model.Doctor
import shifa.uz.data.model.PatientDocument
import shifa.uz.data.model.RemoteCareTask
import shifa.uz.ui.billing.PaymentDetailsScreen
import shifa.uz.ui.bookings.AppointmentDetailsScreen
import shifa.uz.ui.bookings.BookingsList
import shifa.uz.ui.bookings.BookingsListScreen
import shifa.uz.ui.bookings.BookingsScreen
import shifa.uz.ui.bookings.BookingsViewModel
import shifa.uz.ui.bookings.CreateBookingScreen
import shifa.uz.ui.bookings.RescheduleScreen
import shifa.uz.ui.doctors.DoctorProfileScreen
import shifa.uz.ui.documents.DocumentViewerScreen
import shifa.uz.ui.documents.DocumentsScreen
import shifa.uz.ui.documents.DocumentsViewModel
import shifa.uz.ui.home.HomeScreen
import shifa.uz.ui.home.HomeViewModel
import shifa.uz.ui.home.UpcomingScreen
import shifa.uz.ui.messages.ChatTarget
import shifa.uz.ui.messages.ConversationScreen
import shifa.uz.ui.messages.MessagesScreen
import shifa.uz.ui.messages.MessagesViewModel
import shifa.uz.ui.notifications.NotificationLink
import shifa.uz.ui.notifications.NotificationTraySheet
import shifa.uz.ui.notifications.NotificationsScreen
import shifa.uz.ui.notifications.PushViewModel
import shifa.uz.ui.notifications.routedTo
import shifa.uz.ui.profile.ProfileScreen
import shifa.uz.ui.shifaai.ShifaAiChatScreen
import shifa.uz.ui.shifaai.ShifaAiScreen
import shifa.uz.ui.shifaai.ShifaAiViewModel
import shifa.uz.ui.tasks.TaskCheckInScreen
import shifa.uz.ui.tasks.TasksScreen
import shifa.uz.ui.tasks.TasksViewModel
import shifa.uz.ui.theme.ShifaColors
import shifa.uz.ui.theme.ShifaSpacing
import shifa.uz.ui.visit.LiveAppointmentScreen
import shifa.uz.ui.visit.VideoCallScreen
import shifa.uz.ui.widgets.ShifaSubHeader
import shifa.uz.ui.widgets.TrackScreen
import shifa.uz.utils.PushSetup
import shifa.uz.utils.getCurrentInstant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

// Pages over the tabs.
private enum class Page { Account, Notifications }

private val STALE_AFTER = 1.minutes // shorter breaks (a picker, a permission dialog) reload nothing

/**
 * One opening of Payment Details. Not a data class: a new object each time, so the page loads the payment again.
 * [savedReceipt]: the file this opening saved, so a Download after a recreated activity opens it, not a second copy.
 */
private class PaymentTarget(
    val ref: String,
    val source: String,
    var savedReceipt: String? = null,
)

// Kept over a recreated activity (a font-size change, process death), as the page under it is.
private val PaymentTargetSaver =
    Saver<PaymentTarget?, List<String>>(
        save = { it?.let { target -> listOf(target.ref, target.source, target.savedReceipt.orEmpty()) } },
        restore = { (ref, source, saved) -> PaymentTarget(ref, source, saved.ifEmpty { null }) },
    )

/** The signed-in shell (02): tabs under the floating nav bar, pages over it. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun MainScreen(
    onLogOut: (source: String) -> Unit, // events.md §3: `profile` or `session_expired`
    onAccountDeleted: () -> Unit,
) {
    // ViewModels live as long as this session, so nothing of it outlives a logout.
    ScopedViewModels {
        val home = viewModel { HomeViewModel() }
        val documents = viewModel { DocumentsViewModel() }
        val bookings = viewModel { BookingsViewModel() }
        val tasks = viewModel { TasksViewModel() }
        val push = viewModel { PushViewModel() }
        val shifaAi = viewModel { ShifaAiViewModel() }
        val messages = viewModel { MessagesViewModel() }
        val homeState by home.state.collectAsState()
        val aiState by shifaAi.state.collectAsState()
        val messagesState by messages.state.collectAsState()
        var tab by rememberSaveable { mutableStateOf(ShifaTab.Home) }
        var page by rememberSaveable { mutableStateOf<Page?>(null) }
        var list by rememberSaveable { mutableStateOf<BookingsList?>(null) }
        var tasksOpen by rememberSaveable { mutableStateOf(false) }
        var upcomingOpen by rememberSaveable { mutableStateOf(false) }
        // ponytail: not saved, so the viewer closes on process death; a nav library restores it (deferred).
        var viewing by remember { mutableStateOf<PatientDocument?>(null) }
        var checkIn by remember { mutableStateOf<RemoteCareTask?>(null) }
        var appointment by remember { mutableStateOf<Appointment?>(null) }
        var live by remember { mutableStateOf<Appointment?>(null) }
        var call by remember { mutableStateOf<Appointment?>(null) }
        var callMinimized by remember { mutableStateOf(false) }
        var doctor by remember { mutableStateOf<Doctor?>(null) }
        var booking by remember { mutableStateOf<Doctor?>(null) }
        var rescheduling by remember { mutableStateOf<Appointment?>(null) }
        var chat by remember { mutableStateOf<ChatTarget?>(null) }
        var payment by rememberSaveable(stateSaver = PaymentTargetSaver) { mutableStateOf<PaymentTarget?>(null) }
        // "From Appointment" in a payment opened from Billing History: Back from that visit opens them again.
        var visitFromBilling by remember { mutableStateOf<Pair<Appointment, PaymentTarget>?>(null) }
        var profileOnBilling by remember { mutableStateOf(false) }
        LaunchedEffect(page) { if (page == null) profileOnBilling = false }
        val closeVisit = {
            val back = visitFromBilling?.takeIf { it.first === appointment }?.second
            appointment = null
            visitFromBilling = null
            if (back != null) {
                profileOnBilling = true
                page = Page.Account
                payment = back
            }
        }
        var refundTray by remember { mutableStateOf<NotificationLink.ToPayment?>(null) }
        // Every page that opens over the tabs (null when closed); a new one goes here.
        val openPages =
            listOf(
                aiState.chat, chat, list, checkIn, appointment, rescheduling, live, doctor, booking, page, payment,
                viewing, upcomingOpen.takeIf { it }, tasksOpen.takeIf { it }, call.takeIf { !callMinimized },
            )
        val covered = openPages.any { it != null }
        // A field on the page left behind keeps the keyboard up (iOS has no key to hide it): opening a doctor from the
        // search results, a booking, a chat or another tab lets go of it.
        val focus = LocalFocusManager.current
        LaunchedEffect(tab, *openPages.toTypedArray()) { focus.clearFocus() }
        val tabs = rememberSaveableStateHolder()
        val density = LocalDensity.current
        var navPadding by remember { mutableStateOf(PaddingValues()) }
        val follow = { link: NotificationLink ->
            page = null
            when (link) {
                is NotificationLink.ToAppointment -> appointment = link.appointment
                is NotificationLink.ToDocument -> viewing = link.document
                is NotificationLink.ToTask -> checkIn = link.task
                is NotificationLink.ToSigning -> live = link.appointment
                // The push says something changed, so the tab it opens reloads (it only loads itself once).
                NotificationLink.ToBookings -> {
                    tab = ShifaTab.Bookings
                    bookings.load(warmFilters = false)
                }
                NotificationLink.ToDocuments -> {
                    tab = ShifaTab.Documents
                    documents.load()
                }
                NotificationLink.ToTasks -> tasksOpen = true
                is NotificationLink.ToChat -> chat = ChatTarget(link.chatId)
                NotificationLink.ToMessages -> tab = ShifaTab.Messages
                is NotificationLink.ToPayment -> payment = PaymentTarget(link.ref, "notification")
            }
        }
        // The reloads below run whatever tab is open, while each tab collects its own 401 only when shown: the
        // shell collects them too, so an expired session logs out from any tab.
        val logOut by rememberUpdatedState(onLogOut)
        LaunchedEffect(home, messages, bookings, documents, push) {
            merge(home.signedOut, messages.signedOut, bookings.signedOut, documents.signedOut, push.signedOut)
                .collect { logOut("session_expired") }
        }
        // The chats load with the shell, not with their tab, so the Messages tab's unread badge shows from the start.
        LaunchedEffect(messages) { if (messages.state.value.conversations == null) messages.load() }
        PushSetup()
        // Back in front after a while: what's on screen may be hours old, and nothing else reloads it.
        var leftAt by remember { mutableStateOf<TimeMark?>(null) }
        LifecycleResumeEffect(Unit) {
            if ((leftAt?.elapsedNow() ?: Duration.ZERO) >= STALE_AFTER) {
                home.reload()
                messages.load()
                bookings.load(warmFilters = false)
                documents.load()
            }
            onPauseOrDispose { leftAt = TimeSource.Monotonic.markNow() }
        }
        LaunchedEffect(push) {
            launch {
                push.stale.collect {
                    home.reload()
                    messages.load()
                }
            }
            push.open.collect { link ->
                // 13 §3.3: like Flutter's go, the target replaces whatever is open.
                list = null
                upcomingOpen = false
                tasksOpen = false
                checkIn = null
                appointment = null
                live = null
                // A call goes on in its small window.
                if (call != null) callMinimized = true
                doctor = null
                booking = null
                rescheduling = null
                viewing = null
                chat = null
                payment = null
                refundTray = null
                shifaAi.close()
                if (link is NotificationLink.ToPayment && link.notification != null) {
                    // Decision 7d: a refund push shows its tray first; "View payment" then follows the link. The
                    // tray shows this patient's inbox item (PushViewModel.refund), never the push's own text.
                    page = null
                    refundTray = link
                } else {
                    link?.let(follow) ?: run { page = Page.Notifications }
                }
            }
        }
        BackHandler(
            enabled =
                page == null && payment == null && list == null && !upcomingOpen && !tasksOpen && checkIn == null &&
                    viewing == null && appointment == null && live == null && (call == null || callMinimized) &&
                    doctor == null && booking == null && rescheduling == null && aiState.chat == null && chat == null &&
                    tab != ShifaTab.Home,
        ) { tab = ShifaTab.Home }
        // 09 §7: the tab goes when the profile shuts Shifa AI out.
        LaunchedEffect(homeState.shifaAi) {
            if (!homeState.shifaAi) {
                if (tab == ShifaTab.ShifaAi) tab = ShifaTab.Home
                shifaAi.close()
            }
        }
        Box(Modifier.fillMaxSize()) {
            TrackScreen(tab.analyticsScreen)
            // An open page hides the tabs and the bar from screen readers too (they stay composed, so the modifier
            // switches, not the tree).
            Box(Modifier.fillMaxSize().then(if (covered) Modifier.clearAndSetSemantics {} else Modifier)) {
                tabs.SaveableStateProvider(tab) {
                    when (tab) {
                        ShifaTab.Home ->
                            HomeScreen(
                                onNotifications = { page = Page.Notifications },
                                onAccount = { page = Page.Account },
                                onUpcoming = { upcomingOpen = true },
                                onAppointment = { appointment = it },
                                onLive = { live = it },
                                onTasks = { tasksOpen = true },
                                onDoctors = { list = BookingsList.MyDoctors },
                                onDoctor = { doctor = it },
                                onSignedOut = { onLogOut("session_expired") },
                                contentPadding = navPadding,
                                viewModel = home,
                            )
                        ShifaTab.Documents ->
                            DocumentsScreen(
                                avatarUrl = homeState.photoUrl,
                                patientName = homeState.fullName,
                                notificationCount = homeState.unreadNotifications,
                                onNotifications = { page = Page.Notifications },
                                onAccount = { page = Page.Account },
                                onOpen = { viewing = it },
                                onSignedOut = { onLogOut("session_expired") },
                                contentPadding = navPadding,
                                viewModel = documents,
                            )
                        ShifaTab.Bookings ->
                            BookingsScreen(
                                avatarUrl = homeState.photoUrl,
                                notificationCount = homeState.unreadNotifications,
                                onNotifications = { page = Page.Notifications },
                                onAccount = { page = Page.Account },
                                onAppointment = { appointment = it },
                                onDoctor = { doctor = it },
                                onList = { list = it },
                                onSignedOut = { onLogOut("session_expired") },
                                contentPadding = navPadding,
                                viewModel = bookings,
                            )
                        ShifaTab.ShifaAi ->
                            ShifaAiScreen(
                                shifaAi,
                                avatarUrl = homeState.photoUrl,
                                notificationCount = homeState.unreadNotifications,
                                onNotifications = { page = Page.Notifications },
                                onAccount = { page = Page.Account },
                                contentPadding = navPadding,
                            )
                        ShifaTab.Messages ->
                            MessagesScreen(
                                avatarUrl = homeState.photoUrl,
                                notificationCount = homeState.unreadNotifications,
                                onNotifications = { page = Page.Notifications },
                                onAccount = { page = Page.Account },
                                onOpen = { chat = it },
                                onSignedOut = { onLogOut("session_expired") },
                                contentPadding = navPadding,
                                viewModel = messages,
                            )
                        else -> ComingSoon(stringResource(tab.label))
                    }
                }
                ShifaNavBar(
                    tab,
                    { tab = it },
                    Modifier
                        .align(Alignment.BottomCenter)
                        .onSizeChanged { navPadding = PaddingValues(bottom = with(density) { it.height.toDp() }) }
                        .navigationBarsPadding()
                        .padding(ShifaSpacing.Inset.Md),
                    ShifaTab.entries.filter { it != ShifaTab.ShifaAi || homeState.shifaAi },
                    badges = mapOf(ShifaTab.Messages to messagesState.conversations.orEmpty().sumOf { it.unreadCount }),
                )
            }
            // Overlays, later ones on top: a Shifa AI chat → a doctor's chat → a full list → Upcoming → My Tasks → a check-in → details → a live visit → its doctor → Create Booking → a page → Payment Details → a certificate / document → a call;
            // a refund push's tray is a sheet over them.
            // An open page covers the tabs. Without this layer a tap or drag on its empty parts (a header, the canvas)
            // reached the tab underneath: its buttons, its search field, its pull-to-refresh.
            if (covered) Box(Modifier.fillMaxSize().pointerInput(Unit) {})
            if (aiState.chat != null) {
                BackHandler { shifaAi.close() }
                ShifaAiChatScreen(shifaAi, onBack = shifaAi::close, onSignedOut = { onLogOut("session_expired") })
            }
            chat?.let {
                // Back on the list, its unread counts and last messages are refetched.
                val close = {
                    chat = null
                    messages.load()
                }
                BackHandler { close() }
                key(
                    it,
                ) {
                    ScopedViewModels {
                        ConversationScreen(
                            it,
                            onBack = close,
                            onSignedOut = { onLogOut("session_expired") },
                        )
                    }
                }
            }
            list?.let {
                BackHandler { list = null }
                BookingsListScreen(
                    it,
                    bookings,
                    onBack = { list = null },
                    onDoctor = { doctor = it },
                    onAppointment = { appointment = it },
                    onSignedOut = { onLogOut("session_expired") },
                )
            }
            if (upcomingOpen) {
                BackHandler { upcomingOpen = false }
                UpcomingScreen(home, onBack = { upcomingOpen = false }, onAppointment = { appointment = it })
            }
            if (tasksOpen) {
                BackHandler { tasksOpen = false }
                TasksScreen(
                    tasks,
                    onBack = { tasksOpen = false },
                    onTask = { checkIn = it },
                    onSignedOut = { onLogOut("session_expired") },
                )
            }
            checkIn?.let {
                BackHandler { checkIn = null }
                key(it) {
                    ScopedViewModels {
                        TaskCheckInScreen(
                            it,
                            onBack = { checkIn = null },
                            onSubmitted = {
                                tasks.onSubmitted()
                                home.refresh()
                            },
                            onSignedOut = { onLogOut("session_expired") },
                        )
                    }
                }
            }
            appointment?.let {
                BackHandler { closeVisit() }
                key(it) {
                    ScopedViewModels {
                        AppointmentDetailsScreen(
                            it,
                            onBack = closeVisit,
                            onDoctor = { doctor = it },
                            onReschedule = { rescheduling = it },
                            // Like a reschedule: on Bookings, where the "cancelled" notice shows (from Home it showed later).
                            onCancelled = {
                                appointment = null
                                list = null
                                upcomingOpen = false
                                tab = ShifaTab.Bookings
                                bookings.onCancelled()
                                home.refresh()
                            },
                            onSignedOut = { onLogOut("session_expired") },
                            onPaid = {
                                bookings.load(warmFilters = false)
                                home.refresh()
                            },
                        )
                    }
                }
            }
            rescheduling?.let {
                BackHandler { rescheduling = null }
                key(it) {
                    ScopedViewModels {
                        RescheduleScreen(
                            it,
                            onBack = { rescheduling = null },
                            onRescheduled = {
                                rescheduling = null
                                appointment = null
                                list = null
                                tab = ShifaTab.Bookings
                                bookings.onRescheduled()
                                home.refresh()
                            },
                            onSignedOut = { onLogOut("session_expired") },
                        )
                    }
                }
            }
            live?.let {
                BackHandler { live = null }
                key(it) {
                    ScopedViewModels {
                        LiveAppointmentScreen(
                            it,
                            onBack = { live = null },
                            onDoctor = { doctor = it },
                            onJoin = {
                                call = it
                                callMinimized = false
                            },
                            onSignedOut = { onLogOut("session_expired") },
                        )
                    }
                }
            }
            doctor?.let {
                BackHandler { doctor = null }
                key(it) {
                    ScopedViewModels {
                        DoctorProfileScreen(
                            it,
                            onBack = { doctor = null },
                            onCertificate = { viewing = it },
                            onBook = { booking = it },
                            onSignedOut = { onLogOut("session_expired") },
                        )
                    }
                }
            }
            booking?.let {
                BackHandler { booking = null }
                key(it) {
                    ScopedViewModels {
                        CreateBookingScreen(
                            it,
                            onBack = { booking = null },
                            onBooked = { pending ->
                                // 06 §3.1: then /bookings.
                                booking = null
                                doctor = null
                                appointment = null
                                list = null
                                tab = ShifaTab.Bookings
                                bookings.onBooked(pending)
                                home.refresh()
                            },
                            // Figma 1825:17774: paid, the visit's details with Payment Completed.
                            onPaid = { paid ->
                                booking = null
                                doctor = null
                                list = null
                                appointment = paid
                                bookings.load()
                                home.refresh()
                            },
                            onSignedOut = { onLogOut("session_expired") },
                        )
                    }
                }
            }
            page?.let {
                BackHandler { page = null }
                // Each page gets fresh ViewModels, cleared when it closes.
                // Under Payment Details: hidden from screen readers, like the tabs' layer.
                Box(Modifier.fillMaxSize().then(if (payment != null) Modifier.clearAndSetSemantics {} else Modifier)) {
                    key(it) {
                        ScopedViewModels {
                            when (it) {
                                Page.Account ->
                                    ProfileScreen(
                                        onBack = { page = null },
                                        onLogOut = { onLogOut("profile") },
                                        onSignedOut = { onLogOut("session_expired") },
                                        onAccountDeleted = onAccountDeleted,
                                        onProfileChanged = home::onProfileChanged,
                                        onPayment = { payment = PaymentTarget(it, "billing_history") },
                                        startOnBilling = profileOnBilling,
                                    )
                                Page.Notifications ->
                                    NotificationsScreen(
                                        homeState.fullName,
                                        onBack = { page = null },
                                        onLink = follow,
                                        onRead = home::refreshUnread,
                                        onCheckInSubmitted = {
                                            tasks.onSubmitted()
                                            home.refresh()
                                        },
                                        onSignedOut = { onLogOut("session_expired") },
                                    )
                            }
                        }
                    }
                }
            }
            payment?.let {
                BackHandler { payment = null }
                // Over Billing History: like the tabs' layer above, a tap on its empty parts must not reach the list.
                Box(Modifier.fillMaxSize().pointerInput(Unit) {})
                key(it) {
                    ScopedViewModels {
                        PaymentDetailsScreen(
                            it.ref,
                            it.source,
                            savedReceipt = it.savedReceipt,
                            onReceiptSaved = { saved -> it.savedReceipt = saved },
                            onBack = { payment = null },
                            // The details sit under this page, so it closes to show them (as the document viewer does);
                            // from Billing History, Back from them opens it again; from a push or the inbox, the tab.
                            onAppointment = { visit ->
                                if (it.source == "billing_history") visitFromBilling = visit to it
                                payment = null
                                page = null
                                appointment = visit
                            },
                            onSignedOut = { onLogOut("session_expired") },
                        )
                    }
                }
            }
            viewing?.let {
                BackHandler { viewing = null }
                key(it) {
                    ScopedViewModels {
                        DocumentViewerScreen(
                            it,
                            homeState.fullName,
                            onBack = { viewing = null },
                            onDeleted = {
                                viewing = null
                                documents.onDeleted(it.id)
                            },
                            // The details sit under the viewer, so the viewer closes to show them.
                            onAppointment = { visit ->
                                viewing = null
                                appointment = visit
                            },
                        )
                    }
                }
            }
            // Over everything, full screen or in its small window; it handles its own Back.
            call?.let {
                key(it) {
                    ScopedViewModels {
                        VideoCallScreen(
                            it,
                            minimized = callMinimized,
                            onMinimize = { callMinimized = true },
                            onExpand = { callMinimized = false },
                            onClose = {
                                call = null
                                callMinimized = false
                            },
                            onSignedOut = { onLogOut("session_expired") },
                        )
                    }
                }
            }
            refundTray?.let { link ->
                link.notification?.let { n ->
                    NotificationTraySheet(
                        n,
                        link,
                        getCurrentInstant(),
                        homeState.fullName,
                        onClose = { refundTray = null },
                        onCheckIn = {},
                    ) {
                        Analytics.track(AnalyticsEvent.NotificationActionTapped(n.kind, it.routedTo()))
                        refundTray = null
                        follow(it)
                    }
                }
            }
        }
    }
}

/** [content]'s ViewModels are cleared when it leaves the composition. ponytail: a nav library does this per destination (deferred). */
@Composable
internal fun ScopedViewModels(content: @Composable () -> Unit) {
    val owner =
        remember {
            object : ViewModelStoreOwner {
                override val viewModelStore = ViewModelStore()
            }
        }
    DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
    CompositionLocalProvider(LocalViewModelStoreOwner provides owner, content = content)
}

@Composable
internal fun ComingSoon(
    title: String,
    onBack: (() -> Unit)? = null,
) {
    Column(Modifier.fillMaxSize().background(ShifaColors.Bg.Surface).statusBarsPadding()) {
        ShifaSubHeader(title, onBack = onBack)
        Column(
            Modifier.fillMaxSize().background(ShifaColors.Bg.Canvas).padding(ShifaSpacing.Inset.Lg),
            verticalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Lg, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(Res.string.comingSoon),
                style = MaterialTheme.typography.bodyMedium,
                color = ShifaColors.Text.Tertiary,
            )
        }
    }
}
