package com.bluetooth.gamepad.bluetooth

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppQosSettings
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import java.util.concurrent.ExecutorService
import java.util.concurrent.LinkedBlockingQueue
import com.bluetooth.gamepad.motion.MotionStick
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

class BluetoothHidGamepad(context: Context) {

    // Use the application context: this object outlives the Activity (callbacks fire on system
    // threads, the profile proxy and receiver are long-lived), so holding an Activity would leak it.
    private val context: Context = context.applicationContext

    companion object {
        private const val TAG = "BtHidGamepad"

        private const val REGISTER_RETRY_LIMIT = 20
        private const val REGISTER_RETRY_DELAY_MS = 300L
        private const val STOP_DISCONNECT_TIMEOUT_MS = 3000L

        // Instance the foreground service can stop when the task is removed.
        @Volatile
        var current: BluetoothHidGamepad? = null
            private set

        // DInput descriptor: 16 flat buttons + 4 axes (-127..127)
        private val DESCRIPTOR_DINPUT = byteArrayOf(
            0x05, 0x01,                     // Usage Page (Generic Desktop)
            0x09, 0x05,                     // Usage (Game Pad)
            0xA1.toByte(), 0x01,            // Collection (Application)
            0x05, 0x09,                     //   Usage Page (Button)
            0x19, 0x01,                     //   Usage Minimum (1)
            0x29, 0x10,                     //   Usage Maximum (16)
            0x15, 0x00,                     //   Logical Minimum (0)
            0x25, 0x01,                     //   Logical Maximum (1)
            0x75, 0x01,                     //   Report Size (1)
            0x95.toByte(), 0x10,            //   Report Count (16)
            0x81.toByte(), 0x02,            //   Input (Data,Var,Abs)
            0x05, 0x01,                     //   Usage Page (Generic Desktop)
            0x15, 0x81.toByte(),            //   Logical Minimum (-127)
            0x25, 0x7F,                     //   Logical Maximum (127)
            0x09, 0x30,                     //   Usage (X)
            0x09, 0x31,                     //   Usage (Y)
            0x09, 0x32,                     //   Usage (Z)
            0x09, 0x33,                     //   Usage (Rx)
            0x75, 0x08,                     //   Report Size (8)
            0x95.toByte(), 0x04,            //   Report Count (4)
            0x81.toByte(), 0x02,            //   Input (Data,Var,Abs)
            0xC0.toByte()                   // End Collection
        )

        // HID descriptor: 12 buttons + hat switch (4 bits) + 4 axes (-127..127)
        // Report layout (6 bytes): [btn0-7][btn8-11(lo4)+hat(hi4)][lx][ly][rx][ry]
        private val DESCRIPTOR_HID = byteArrayOf(
            0x05, 0x01,                     // Usage Page (Generic Desktop)
            0x09, 0x05,                     // Usage (Game Pad)
            0xA1.toByte(), 0x01,            // Collection (Application)
            0x05, 0x09,                     //   Usage Page (Button)
            0x09, 0x01,                     //   Usage (Button 1) A
            0x09, 0x02,                     //   Usage (Button 2) B
            0x09, 0x04,                     //   Usage (Button 4) X
            0x09, 0x05,                     //   Usage (Button 5) Y
            0x09, 0x09,                     //   Usage (Button 9) LB  -> bit4, browser maps by usage# so LT(7)<LB(9)
            0x09, 0x0A,                     //   Usage (Button 10) RB -> bit5
            0x09, 0x07,                     //   Usage (Button 7) LT  -> bit6
            0x09, 0x08,                     //   Usage (Button 8) RT  -> bit7
            0x09, 0x0B,                     //   Usage (Button 11) Select
            0x09, 0x0C,                     //   Usage (Button 12) Start
            0x09, 0x0E,                     //   Usage (Button 14) L3
            0x09, 0x0F,                     //   Usage (Button 15) R3
            0x15, 0x00,                     //   Logical Minimum (0)
            0x25, 0x01,                     //   Logical Maximum (1)
            0x75, 0x01,                     //   Report Size (1)
            0x95.toByte(), 0x0C,            //   Report Count (12)
            0x81.toByte(), 0x02,            //   Input (Data,Var,Abs)
            0x05, 0x01,                     //   Usage Page (Generic Desktop)
            0x09, 0x39,                     //   Usage (Hat switch)
            0x15, 0x00,                     //   Logical Minimum (0)
            0x25, 0x08,                     //   Logical Maximum (8)
            0x35, 0x00,                     //   Physical Minimum (0)
            0x46, 0x3B, 0x01,              //   Physical Maximum (315) degrees
            0x65, 0x14,                     //   Unit (Eng Rot: Degree)
            0x75, 0x04,                     //   Report Size (4)
            0x95.toByte(), 0x01,            //   Report Count (1)
            0x81.toByte(), 0x42,            //   Input (Data,Var,Abs,No Null/Null State)
            0x05, 0x01,                     //   Usage Page (Generic Desktop)
            0x15, 0x81.toByte(),            //   Logical Minimum (-127)
            0x25, 0x7F,                     //   Logical Maximum (127)
            0x09, 0x30,                     //   Usage (X)
            0x09, 0x31,                     //   Usage (Y)
            0x09, 0x32,                     //   Usage (Z)
            0x09, 0x35,                     //   Usage (Rz)
            0x75, 0x08,                     //   Report Size (8)
            0x95.toByte(), 0x04,            //   Report Count (4)
            0x81.toByte(), 0x02,            //   Input (Data,Var,Abs)
            0xC0.toByte()                   // End Collection
        )

        // Button bit indices for DInput (16-button flat layout)
        const val BUTTON_A = 0
        const val BUTTON_B = 1
        const val BUTTON_X = 2
        const val BUTTON_Y = 3
        const val BUTTON_LB = 4
        const val BUTTON_RB = 5
        const val BUTTON_LT = 6
        const val BUTTON_RT = 7
        const val BUTTON_SELECT = 8
        const val BUTTON_START = 9
        const val BUTTON_L3 = 10
        const val BUTTON_R3 = 11
        const val BUTTON_DPAD_UP = 12
        const val BUTTON_DPAD_DOWN = 13
        const val BUTTON_DPAD_LEFT = 14
        const val BUTTON_DPAD_RIGHT = 15

        // Hat switch values for HID mode (1=N,2=NE..8=NW, 9=neutral — matches Logical Max 8, value 9 = no-direction)
        const val HAT_UP        = 1
        const val HAT_UP_RIGHT  = 2
        const val HAT_RIGHT     = 3
        const val HAT_DOWN_RIGHT= 4
        const val HAT_DOWN      = 5
        const val HAT_DOWN_LEFT = 6
        const val HAT_LEFT      = 7
        const val HAT_UP_LEFT   = 8
        const val HAT_NEUTRAL   = 9
    }

    private var bluetoothAdapter: BluetoothAdapter? = null
    private var hidDevice: BluetoothHidDevice? = null
    private val btStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            if (intent.action != BluetoothAdapter.ACTION_STATE_CHANGED) return
            val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
            if (state == BluetoothAdapter.STATE_TURNING_OFF || state == BluetoothAdapter.STATE_OFF) {
                // Each getProfileProxy adds a connector; leaking one double-delivers onServiceConnected.
                hidDevice?.let { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, it) }
                hidDevice = null
                connectedDevice = null
                activeDevice = null
                registerAttempts.set(0)
                markDisconnected()
                Log.d(TAG, "BT turned off — state reset")
                onStatusChanged?.invoke()
            } else if (state == BluetoothAdapter.STATE_ON && hidDevice == null) {
                // Bluetooth re-enabled after launch — re-bind the profile so the gamepad works
                // without restarting the app. onServiceConnected re-registers the HID app.
                Log.d(TAG, "BT turned on — re-acquiring HID profile proxy")
                acquireProfileProxy()
            }
        }
    }
    @Volatile
    var connectedDevice: BluetoothDevice? = null
        private set

    @Volatile
    var isConnected = false
        private set
    @Volatile
    var isAppRegistered = false
        private set
    @Volatile
    var connectionState = BluetoothProfile.STATE_DISCONNECTED
        private set
    @Volatile
    var ownDeviceName: String = ""
        private set
    @Volatile
    var connectedDeviceName: String = ""
        private set
    @Volatile
    var isWindowsDInputMode: Boolean = false
    @Volatile
    var minStickGapMs: Long = PollingRate.DEFAULT.gapMs
        set(value) {
            field = value
            sendLock.withLock { sendReady.signalAll() }
        }

    // 6-byte report: [buttons_lo, buttons_hi_with_hat, lx, ly, rx, ry]
    private val report = ByteArray(6)
    private val reportLock = Any()

    // Last state queued, guarded by reportLock; identical consecutive states are skipped.
    private var lastEnqueued: ByteArray? = null

    // Reports not yet handed to the stack, guarded by sendLock. Consecutive stick-only changes collapse into
    // the newest entry; a button change always gets its own entry so no press or release is lost.
    private val pending = ArrayDeque<ByteArray>()
    private val sendLock = ReentrantLock()
    private val sendReady = sendLock.newCondition()
    private var lastSent: ByteArray? = null
    private var lastSendStartNs = 0L
    private var lastDelivered: ByteArray? = null
    private var sender: Thread? = null

    private fun resetSenderState() {
        sendLock.withLock {
            lastSendStartNs = 0L
            lastDelivered = null
            lastSent = null
            pending.clear()
            sendReady.signalAll()
        }
    }

    private fun markDisconnected() {
        isConnected = false
        isAppRegistered = false
        connectionState = BluetoothProfile.STATE_DISCONNECTED
        resetSenderState()
    }

    private fun setSendsSuppressed(suppressed: Boolean) {
        sendLock.withLock {
            sendsSuppressed = suppressed
            sendReady.signalAll()
        }
    }

    private val callbackExecutor: ExecutorService = newExecutor()

    // Makes queued sends abandon instead of burning 40 ms of retries each while the link goes down.
    @Volatile
    private var sendsSuppressed = false

    var onStatusChanged: (() -> Unit)? = null
    var onConnectRejected: (() -> Unit)? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private val registerAttempts = AtomicInteger(0)

    // Device queued while HID profile/app is still initialising — connected automatically once ready
    @Volatile
    private var pendingConnectDevice: BluetoothDevice? = null

    @Volatile
    private var pendingModeSwitch = false

    // Device in any non-DISCONNECTED state (connectedDevice is only set once CONNECTED).
    @Volatile
    private var activeDevice: BluetoothDevice? = null

    @Volatile
    private var stopCompletion: (() -> Unit)? = null

    @Volatile
    private var stopping = false

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            isAppRegistered = registered
            Log.d(TAG, "onAppStatusChanged registered=$registered device=${pluggedDevice?.address}")
            if (registered) registerAttempts.set(0)
            onStatusChanged?.invoke()
            // hidDevice is only null after stop(), so any other unregister is the stack's doing.
            if (!registered && hidDevice != null && !stopping) {
                scheduleRegister()
                return
            }
            if (registered) {
                pendingConnectDevice?.let { device ->
                    pendingConnectDevice = null
                    beginConnect(device)
                }
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
            connectionState = state
            activeDevice = if (state == BluetoothProfile.STATE_DISCONNECTED) null else device
            if (state == BluetoothProfile.STATE_CONNECTED) {
                connectedDevice = device
                isConnected = true
                setSendsSuppressed(false)
                connectedDeviceName = try {
                    device?.name ?: device?.address ?: "Unknown"
                } catch (_: SecurityException) {
                    device?.address ?: "Unknown"
                }
                synchronized(reportLock) {
                    resetReport()
                    if (!isWindowsDInputMode) report[1] = ((HAT_NEUTRAL and 0x0F) shl 4).toByte()
                    sendReportLocked()
                }
            } else if (state == BluetoothProfile.STATE_DISCONNECTED) {
                connectedDevice = null
                isConnected = false
                connectedDeviceName = ""
                resetSenderState()
                if (stopCompletion != null) {
                    mainHandler.post { finishStop() }
                    return
                }
                if (pendingModeSwitch) {
                    pendingModeSwitch = false
                    hidDevice?.let { hid -> mainHandler.post { reRegister(hid) } }
                }
            }
            Log.d(TAG, "onConnectionStateChanged state=$state device=${device?.address}")
            onStatusChanged?.invoke()
        }
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile?) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            if (stopping) {
                bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy)
                return
            }
            hidDevice = proxy as BluetoothHidDevice
            registerAttempts.set(0)
            Log.d(TAG, "HID profile service connected")
            onStatusChanged?.invoke()
            registerApp()
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                hidDevice = null
                connectedDevice = null
                activeDevice = null
                connectedDeviceName = ""
                markDisconnected()
                Log.d(TAG, "HID profile service disconnected")
                onStatusChanged?.invoke()
            }
        }
    }

    fun start(): Boolean {
        current = this
        stopping = false
        setSendsSuppressed(false)
        registerAttempts.set(0)
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        bluetoothAdapter = manager?.adapter ?: return false
        if (sender == null) startSender()
        ownDeviceName = try {
            bluetoothAdapter?.name ?: "Unknown"
        } catch (_: SecurityException) {
            "Unknown"
        }
        // BT state changes are sent by the system — must be EXPORTED
        androidx.core.content.ContextCompat.registerReceiver(
            context,
            btStateReceiver,
            IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
            androidx.core.content.ContextCompat.RECEIVER_EXPORTED
        )
        return acquireProfileProxy()
    }

    // Binds the HID profile proxy. onServiceConnected then registers the app, so callers must not
    // register separately. Safe to call again after Bluetooth is re-enabled.
    private fun acquireProfileProxy(): Boolean {
        val adapter = bluetoothAdapter ?: return false
        return try {
            adapter.getProfileProxy(context, profileListener, BluetoothProfile.HID_DEVICE)
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException acquiring HID profile proxy", e)
            false
        }
    }

    fun switchMode(windowsDInput: Boolean) {
        if (isWindowsDInputMode == windowsDInput) return
        isWindowsDInputMode = windowsDInput
        synchronized(reportLock) { resetReport() }
        val hid = hidDevice ?: return
        // Unregistering while a host is connected leaves the stack stuck in DISCONNECTING.
        if (connectionState != BluetoothProfile.STATE_DISCONNECTED) {
            pendingModeSwitch = true
            disconnectActive()
            mainHandler.postDelayed({ resolvePendingModeSwitch() }, STOP_DISCONNECT_TIMEOUT_MS)
            return
        }
        reRegister(hid)
    }

    // The disconnect may never land, so re-register only once the link is really down.
    private fun resolvePendingModeSwitch() {
        if (!pendingModeSwitch) return
        val hid = hidDevice ?: return
        if (connectionState != BluetoothProfile.STATE_DISCONNECTED && activeDevice != null) return
        pendingModeSwitch = false
        reRegister(hid)
    }

    private fun disconnectActive(): Boolean {
        setSendsSuppressed(true)
        val hid = hidDevice ?: return false
        val device = activeDevice ?: return false
        return try {
            hid.disconnect(device)
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException disconnect", e)
            false
        }
    }

    private fun reRegister(hid: BluetoothHidDevice) {
        if (stopping) return
        registerAttempts.set(0)
        try {
            hid.unregisterApp()
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException unregisterApp", e)
            registerApp()
            return
        }
        // With nothing registered the stack sends no registered=false, so register on a delay.
        if (!isAppRegistered) scheduleRegister()
    }

    fun retryRegister() {
        if (stopping || isAppRegistered) return
        registerAttempts.set(0)
        registerApp()
    }

    // Accepted-then-dropped registers must count too, or that pair loops forever with no delay.
    private fun scheduleRegister() {
        if (stopping) return
        if (registerAttempts.incrementAndGet() > REGISTER_RETRY_LIMIT) {
            Log.w(TAG, "registerApp gave up after $REGISTER_RETRY_LIMIT attempts")
            return
        }
        mainHandler.postDelayed({
            if (!isAppRegistered && !stopping) registerApp()
        }, REGISTER_RETRY_DELAY_MS)
    }

    private fun registerApp() {
        if (stopping) return
        val hid = hidDevice ?: return
        val descriptor = if (isWindowsDInputMode) DESCRIPTOR_DINPUT else DESCRIPTOR_HID
        val sdp = BluetoothHidDeviceAppSdpSettings(
            "Bluetooth Gamepad",
            "Bluetooth Gamepad",
            "Android",
            BluetoothHidDevice.SUBCLASS2_GAMEPAD,
            descriptor
        )
        val qos = BluetoothHidDeviceAppQosSettings(
            BluetoothHidDeviceAppQosSettings.SERVICE_BEST_EFFORT,
            16000, 64, 0, 11250, BluetoothHidDeviceAppQosSettings.MAX
        )
        val accepted = try {
            // First attempt with low-latency QoS; if rejected by an OEM stack, fall back to default
            if (registerAttempts.get() <= 2) {
                hid.registerApp(sdp, null, qos, callbackExecutor, hidCallback)
            } else {
                hid.registerApp(sdp, null, null, callbackExecutor, hidCallback)
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException registerApp", e)
            return
        }
        // The stack rejects a register that lands before the previous app is fully torn down.
        if (!accepted) {
            Log.d(TAG, "registerApp rejected, retry ${registerAttempts.get() + 1}")
            scheduleRegister()
        }
    }

    fun connectDevice(device: BluetoothDevice) {
        if (hidDevice == null || !isAppRegistered) {
            // Profile or app not ready yet — queue and connect automatically once registered
            pendingConnectDevice = device
            if (!isAppRegistered && hidDevice != null && !stopping) {
                registerAttempts.set(0)
                registerApp()
            }
            Toast.makeText(context, "Initialising… will connect shortly", Toast.LENGTH_SHORT).show()
            return
        }
        pendingConnectDevice = null
        beginConnect(device)
    }

    // Record CONNECTING synchronously: the stack reports it too late to guard stop()/switchMode().
    private fun beginConnect(device: BluetoothDevice) {
        val hid = hidDevice ?: return
        activeDevice = device
        connectionState = BluetoothProfile.STATE_CONNECTING
        setSendsSuppressed(false)
        val requested = try {
            hid.connect(device)
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException connect", e)
            false
        }
        if (!requested) {
            activeDevice = null
            connectionState = BluetoothProfile.STATE_DISCONNECTED
            resetSenderState()
            onConnectRejected?.invoke()
        }
        onStatusChanged?.invoke()
    }

    fun cancelConnect(device: BluetoothDevice) {
        pendingConnectDevice = null
        setSendsSuppressed(true)
        val hid = hidDevice ?: return
        try {
            hid.disconnect(device)
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException disconnect", e)
        }
    }

    private fun setButtonStateInternal(index: Int, pressed: Boolean) {
        if (index !in 0..15) return
        // Bits 12-15 are DPAD — only valid in DInput mode; HID mode uses hat switch
        if (index > 11 && !isWindowsDInputMode) return
        val byteIndex = index / 8
        val bitMask = 1 shl (index % 8)
        if (pressed) {
            report[byteIndex] = (report[byteIndex].toInt() or bitMask).toByte()
        } else {
            report[byteIndex] = (report[byteIndex].toInt() and bitMask.inv()).toByte()
        }
    }

    fun setButtonState(index: Int, pressed: Boolean) {
        synchronized(reportLock) {
            setButtonStateInternal(index, pressed)
            sendReportLocked()
        }
    }

    fun setDpadState(up: Boolean, down: Boolean, left: Boolean, right: Boolean) {
        if (!isWindowsDInputMode) return
        synchronized(reportLock) {
            setButtonStateInternal(BUTTON_DPAD_UP, up)
            setButtonStateInternal(BUTTON_DPAD_DOWN, down)
            setButtonStateInternal(BUTTON_DPAD_LEFT, left)
            setButtonStateInternal(BUTTON_DPAD_RIGHT, right)
            sendReportLocked()
        }
    }

    fun setHat(hatValue: Int) {
        if (isWindowsDInputMode) return
        synchronized(reportLock) {
            // hat in upper 4 bits of report[1]; lower 4 bits are buttons 8-11
            report[1] = ((report[1].toInt() and 0x0F) or ((hatValue and 0x0F) shl 4)).toByte()
            sendReportLocked()
        }
    }

    // Zero every control and transmit the neutral state (used when the input surface restarts).
    fun resetAll() {
        synchronized(reportLock) {
            resetReport()
            if (!isWindowsDInputMode) report[1] = ((HAT_NEUTRAL and 0x0F) shl 4).toByte()
            sendReportLocked()
        }
    }

    // Each stick has two independent input sources, on-screen touch and motion (gyro).
    // Each source updates only its own component; the gamepad composes them into the single
    // axis so there is exactly one writer for each report byte and the two never race.
    private var leftTouchX = 0f
    private var leftTouchY = 0f
    private var leftMotionX = 0f
    private var leftMotionY = 0f

    fun setLeftStick(x: Float, y: Float) {
        synchronized(reportLock) {
            leftTouchX = x
            leftTouchY = y
            applyLeftStick()
            sendReportLocked()
        }
    }

    private var rightTouchX = 0f
    private var rightTouchY = 0f
    private var rightMotionX = 0f
    private var rightMotionY = 0f

    fun setRightStickTouch(x: Float, y: Float) {
        synchronized(reportLock) {
            rightTouchX = x
            rightTouchY = y
            applyRightStick()
            sendReportLocked()
        }
    }

    // Motion drives one stick at a time; the other stick's motion component is cleared.
    fun setMotionStick(stick: MotionStick, x: Float, y: Float) {
        synchronized(reportLock) {
            val left = stick == MotionStick.LEFT
            leftMotionX = if (left) x else 0f
            leftMotionY = if (left) y else 0f
            rightMotionX = if (left) 0f else x
            rightMotionY = if (left) 0f else y
            applyLeftStick()
            applyRightStick()
            sendReportLocked()
        }
    }

    // Must be called while holding reportLock.
    private fun applyLeftStick() {
        report[2] = floatToByte(leftTouchX + leftMotionX)
        report[3] = floatToByte(leftTouchY + leftMotionY)
    }

    // Must be called while holding reportLock.
    private fun applyRightStick() {
        report[4] = floatToByte(rightTouchX + rightMotionX)
        report[5] = floatToByte(rightTouchY + rightMotionY)
    }

    // Zeroes the report and the cached stick components. Must be called while holding reportLock.
    private fun resetReport() {
        report.fill(0)
        leftTouchX = 0f
        leftTouchY = 0f
        leftMotionX = 0f
        leftMotionY = 0f
        rightTouchX = 0f
        rightTouchY = 0f
        rightMotionX = 0f
        rightMotionY = 0f
        // Force the next send to transmit afresh rather than comparing against a stale snapshot.
        lastEnqueued = null
    }

    private fun floatToByte(f: Float): Byte {
        val clamped = f.coerceIn(-1f, 1f)
        return Math.round(clamped * 127f).toByte()
    }

    // Must be called while holding reportLock.
    private fun sendReportLocked() {
        if (lastEnqueued != null && report.contentEquals(lastEnqueued)) return
        val snapshot = report.clone()
        lastEnqueued = snapshot
        sendLock.withLock {
            val tail = pending.lastOrNull()
            if (tail != null && StickPacer.sameButtons(tail, snapshot)) pending[pending.lastIndex] = snapshot else pending.addLast(snapshot)
            sendReady.signal()
        }
    }

    private fun startSender() {
        sender = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_DISPLAY)
            try {
                while (!stopping) nextReport()?.let { transmit(it) }
            } catch (_: InterruptedException) {
            }
        }, "hid-send").apply { start() }
    }

    // Returns the report due now, or null once stopping; stick-only changes are paced.
    private fun nextReport(): ByteArray? = sendLock.withLock {
        while (!stopping) {
            val head = pending.firstOrNull()
            val action = StickPacer.nextDispatch(
                head = head,
                delivered = lastDelivered,
                pendingCount = pending.size,
                lastSendStartNs = lastSendStartNs,
                nowNs = SystemClock.elapsedRealtimeNanos(),
                minGapNs = minStickGapMs * 1_000_000L,
                connected = isConnected,
                hasLastSent = lastSent != null,
                suppressed = sendsSuppressed
            )
            when (action) {
                DispatchAction.Send -> {
                    if (head == null) return lastSent?.clone()
                    pending.removeFirst()
                    lastSent = head
                    return head
                }
                is DispatchAction.Wait -> sendReady.await(action.waitNs, TimeUnit.NANOSECONDS)
                DispatchAction.Idle -> sendReady.await()
                DispatchAction.DropStale -> pending.removeFirst()
            }
        }
        null
    }

    private fun transmit(snapshot: ByteArray) {
        val device = connectedDevice ?: return
        val hid = hidDevice ?: return
        val startNs = SystemClock.elapsedRealtimeNanos()
        try {
            while (!sendsSuppressed && !stopping && connectedDevice === device) {
                sendLock.withLock { lastSendStartNs = SystemClock.elapsedRealtimeNanos() }
                if (hid.sendReport(device, 0, snapshot)) {
                    sendLock.withLock { lastDelivered = snapshot }
                    return
                }
                val elapsedNs = SystemClock.elapsedRealtimeNanos() - startNs
                val decision = sendLock.withLock {
                    StickPacer.afterFailedSend(snapshot, lastDelivered, pending.size, elapsedNs)
                }
                when (decision) {
                    is RetryDecision.After -> if (!waitForRetry(snapshot, decision.delayMs)) return
                    is RetryDecision.GiveUp -> {
                        if (decision.wasButtonChange) {
                            Log.w(TAG, "Dropped button change report after ${elapsedNs / 1_000_000} ms retry limit")
                        }
                        return
                    }
                }
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException sendReport", e)
        }
    }

    private fun waitForRetry(snapshot: ByteArray, delayMs: Long): Boolean {
        val deadlineNs = SystemClock.elapsedRealtimeNanos() + delayMs * 1_000_000L
        return sendLock.withLock {
            while (!sendsSuppressed && !stopping) {
                val waitNs = StickPacer.retryWaitNs(
                    snapshot, lastDelivered, pending.size, deadlineNs, SystemClock.elapsedRealtimeNanos()
                )
                if (waitNs <= 0L) break
                sendReady.await(waitNs, TimeUnit.NANOSECONDS)
            }
            !StickPacer.isStale(snapshot, lastDelivered, pending.size)
        }
    }

    // Unregistering while a host is connected wedges the stack, so disconnect first and finish
    // once DISCONNECTED arrives (or the timeout passes). onStopped runs on the main thread.
    fun stop(onStopped: () -> Unit = {}) {
        val previous = stopCompletion
        if (previous != null) {
            stopCompletion = { previous(); onStopped() }
            return
        }
        stopCompletion = onStopped
        stopping = true
        setSendsSuppressed(true)
        Log.d(TAG, "stop() state=$connectionState device=${activeDevice != null}")
        onStatusChanged = null
        pendingConnectDevice = null
        pendingModeSwitch = false
        mainHandler.removeCallbacksAndMessages(null)
        try { context.unregisterReceiver(btStateReceiver) } catch (_: Exception) {}
        if (hidDevice != null && connectionState != BluetoothProfile.STATE_DISCONNECTED) {
            disconnectActive()
            mainHandler.postDelayed({ finishStop() }, STOP_DISCONNECT_TIMEOUT_MS)
        } else {
            finishStop()
        }
    }

    private fun finishStop() {
        val done = stopCompletion ?: return
        stopCompletion = null
        mainHandler.removeCallbacksAndMessages(null)
        val hid = hidDevice
        // unregisterApp() is per-UID: a superseded instance would tear down the live session.
        val superseded = current !== this
        // Unregistering while the link is up wedges the stack; only the timeout path can land here.
        val linkDown = connectionState == BluetoothProfile.STATE_DISCONNECTED
        Log.d(TAG, "finishStop linkDown=$linkDown superseded=$superseded")
        hidDevice = null
        connectedDevice = null
        activeDevice = null
        markDisconnected()
        if (!superseded) {
            if (linkDown) {
                try {
                    hid?.unregisterApp()
                } catch (e: SecurityException) {
                    Log.e(TAG, "SecurityException unregisterApp", e)
                }
            }
            hid?.let { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, it) }
            current = null
        }
        sender?.interrupt()
        sender = null
        done()
    }

    // DiscardPolicy: a task submitted after shutdown is dropped rather than thrown on a binder thread.
    private fun newExecutor(): ExecutorService =
        ThreadPoolExecutor(1, 1, 30L, TimeUnit.SECONDS, LinkedBlockingQueue(), ThreadPoolExecutor.DiscardPolicy())
            .apply { allowCoreThreadTimeOut(true) }
}
