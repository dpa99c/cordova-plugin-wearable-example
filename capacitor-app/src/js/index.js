import $ from 'jquery';

const CAPABILITY_WEAR_OS = "cordova_wearable_wearos";
const PATH_MESSAGES = "/data";
const NOTIFICATION_TITLE = "Wearable example";
const NOTIFICATION_TEXT = "Listening for watch messages";
const STATE_KEYS = Object.freeze({ alpha: "alpha", beta: "beta" });
const EVENT_NAMES = Object.freeze({
    paired: "isPairedChanged",
    connected: "isConnectedChanged",
    reachability: "sessionReachabilityDidChange",
    stateChanged: "stateChanged"
});
const ERROR_MESSAGES = Object.freeze({
    notSupported: "Wearable API not supported on this device",
    notPaired: "No paired WearOS device found",
    notConnected: "Not connected to a WearOS device with watch app installed"
});
const PHONE_MESSAGE_TEXT = "message from phone app";

var pluginConfig = {
    enableLogging: true,
    capability: CAPABILITY_WEAR_OS,
    path: PATH_MESSAGES,
    notificationTitle: NOTIFICATION_TITLE,
    notificationText: NOTIFICATION_TEXT
};

var configured = false;
var previousConnectivityState = null;

var $watchLog;


/**
 * Called when the device is ready
 * Initializes the wearable plugin and registers a listener for data from the watch.
 * If successful, the app is ready to send and receive data from the watch.
 */
async function onDeviceReady() {
    Capacitor.Plugins.SplashScreen.hide()
    
    console.log('Running Capacitor on ' + Capacitor.getPlatform());
    $watchLog = $('#watch-log');

    $('#alpha').on('click', onPressAlpha);
    $('#beta').on('click', onPressBeta);
    $('#message').on('click', onPressMessage);
    $('#connect').on('click', onConnect);
    $('#disconnect').on('click', onDisconnect);

    document.addEventListener('pause', onPause, false);
    document.addEventListener('resume', onResume, false);

    prependToWatchLog('Initializing wearable plugin...');

    try {
        const isSupportedResult = await Wearable.isSupported();
        if(!isSupportedResult.isSupported){
            throw ERROR_MESSAGES.notSupported;
        }

        // Configure plugin one-time with minimal impact
        try {
            await Wearable.configure(pluginConfig);
            configured = true;
            prependToWatchLog('Wearable plugin configured');

                // Register listener (callback-style)
                await Wearable.registerMessageListener(onReceiveData);
                prependToWatchLog('Message listener registered');

                // Register a state listener so the Cordova UI mirrors watch-side state
                await Wearable.registerStateListener(onReceiveState);
                prependToWatchLog('State listener registered');
        } catch (err) {
            prependToWatchLog('Error configuring wearable plugin: ' + err, 'error');
        }

    // Register plugin event listener for pairing/connectivity changes
    await Wearable.registerEventListener(onPluginEvent);

        
    } catch (err) {
        prependToWatchLog('Error initializing wearable plugin: ' + err, 'error');
    }
}

function onPluginEvent(evt){
    try {
        if (evt && evt.event === EVENT_NAMES.paired) {
            prependToWatchLog('Pairing state: ' + (evt.value ? 'paired' : 'not paired'), evt.value ? 'info' : 'error');
        } else if (evt && evt.event === EVENT_NAMES.connected) {
            previousConnectivityState = evt.value;
            prependToWatchLog('Connection state: ' + (evt.value ? 'connected' : 'not connected'), evt.value ? 'info' : 'error');
        } else if (evt && evt.event === EVENT_NAMES.reachability) {
            prependToWatchLog('Reachability changed: ' + JSON.stringify({ isReachable: evt.isReachable, nodes: evt.nodes }));
        }
    } catch (e) {
        console.error('Error handling plugin event', e);
    }
}


function onPause() {
    console.log("App paused");
    prependToWatchLog('App paused');
}

function onResume() {
    console.log("App resumed");
    prependToWatchLog('App resumed');
}

/* 
* Callback for receiving data from the watch
*/
function onReceiveData(data){
    try{
        const dataStr = JSON.stringify(data);
        console.log("Data received from watch: " + dataStr);

        // Show alerts only for raw text messages or explicit message JSON: { type: 'message', message: '...' }
        try {
            const parsed = typeof data === 'object' ? data : JSON.parse(dataStr);
            if (parsed && typeof parsed === 'object' && parsed.type === 'message' && parsed.message) {
                alert(parsed.message);
                prependToWatchLog('Alert shown for message: ' + parsed.message);
                return;
            }
        } catch (e) {
            // Not JSON -> show raw
            try {
                alert(dataStr);
                prependToWatchLog('Alert shown for raw message: ' + dataStr);
                return;
            } catch (ee) {}
        }

        prependToWatchLog("Message from watch: " + dataStr);
    } catch (error) {
        console.error("Error processing received data: " + error);
    }
}

async function onPressAlpha(e){
    const $button = $(e.currentTarget);
    $button.toggleClass("selected");
    const isSelected = $button.hasClass("selected");
    // Use StateSync API so watch and phone stay in sync
    try {
        await Wearable.setState(STATE_KEYS.alpha, isSelected);
        prependToWatchLog('Set UI button state alpha=' + isSelected);
    } catch (err) {
        // Fallback to message send if state API not available
        await sendSelectionState(STATE_KEYS.alpha, isSelected);
    }
}

async function onPressBeta(e){
    const $button = $(e.currentTarget);
    $button.toggleClass("selected");
    const isSelected = $button.hasClass("selected");
    try {
        await Wearable.setState(STATE_KEYS.beta, isSelected);
        prependToWatchLog('Set UI button state beta=' + isSelected);
    } catch (err) {
        await sendSelectionState(STATE_KEYS.beta, isSelected);
    }
}

async function onPressMessage(e){
    // Send a simple phone-originated message to the watch
    const payload = { message: PHONE_MESSAGE_TEXT };
    try {
        await Wearable.sendMessageToWatch(payload);
        prependToWatchLog('Sent message to watch: ' + JSON.stringify(payload));
    } catch (err) {
        prependToWatchLog('Error sending message to watch: ' + err, 'error');
    }
}

/**
 * State listener callback — updates UI to reflect materialized state from plugin
 */
function onReceiveState(stateEvent){
    try {
        prependToWatchLog('State update received: ' + JSON.stringify(stateEvent));
        if (stateEvent && typeof stateEvent === 'object' && stateEvent.event === EVENT_NAMES.stateChanged && stateEvent.state) {
            const state = stateEvent.state;
            if (state[STATE_KEYS.alpha] !== undefined) {
                const alphaBool = !!state[STATE_KEYS.alpha];
                if (alphaBool) $('#alpha').addClass('selected'); else $('#alpha').removeClass('selected');
            }
            if (state[STATE_KEYS.beta] !== undefined) {
                const betaBool = !!state[STATE_KEYS.beta];
                if (betaBool) $('#beta').addClass('selected'); else $('#beta').removeClass('selected');
            }
        }else{
            prependToWatchLog('Invalid state event received: ' + JSON.stringify(stateEvent), 'error');
        }
    } catch (e) {
        console.error('Failed to apply state update', e);
    }
}

/* 
* Send message button pressed
* Sends the text in the input box to the watch.
* Our example watch app expects a message with key "message" and a string value
*/
async function sendSelectionState(selection, state){
    const supportedResult = await Wearable.isSupported();
    if(!supportedResult || supportedResult.isSupported !== true){
        prependToWatchLog(ERROR_MESSAGES.notSupported, 'error');
        return;
    }
    const pairedResult = await Wearable.isPaired();
    if(!pairedResult || pairedResult.isPaired !== true){
        prependToWatchLog(ERROR_MESSAGES.notPaired, 'error');
        return;
    }
    const connectedResult = await Wearable.isConnected();
    if(!connectedResult || connectedResult.isConnected !== true){
        prependToWatchLog(ERROR_MESSAGES.notConnected, 'error');
        return;
    }

    var data = {
        type: "button_state",
        selection: selection,
        state: state
    };
    try {
        await Wearable.sendMessageToWatch(data);
        prependToWatchLog('Sent state to watch: ' + JSON.stringify(data));
    } catch (err) {
        prependToWatchLog('Error sending state to watch: ' + err, 'error');
    }
}


function prependToWatchLog(message, className){
    message = message.replace(/\n/g, "<br/>");
    $watchLog.prepend('<span>&gt;&nbsp;<span class="message ' + className + '">' +message + '</span></span>' + "<br/><br/>" );
    if(className === "error"){
        console.error(message);
    } else {
        console.log(message);
    }
}


function clearWatchLog(){
    $watchLog.empty();
}


document.addEventListener('deviceready', onDeviceReady, false);

async function onConnect(){
    try {
        if(!configured){
            await Wearable.configure(pluginConfig);
            configured = true;
        }
        await Wearable.startConnectivity();
        $('body').addClass('connected');
        prependToWatchLog('Connectivity started');
    } catch (err) {
        prependToWatchLog('Error starting connectivity: ' + err, 'error');
    }
}

async function onDisconnect(){
    try {
        await Wearable.stopConnectivity();
        prependToWatchLog('Connectivity stopped');
        $('body').removeClass('connected');
    } catch (err) {
        prependToWatchLog('Error stopping connectivity: ' + err, 'error');
    }
}
