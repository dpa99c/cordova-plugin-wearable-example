var pluginConfig = {
    enableLogging: true,

    // Android only:

    // These must match the watch app's expected capability and path.
    // Capability is used by the Cordova plugin to find paired devices that expose the watch app.
    capability: "cordova_wearable_wearos",

    // PATH is the message path the watch app listens on (watch side filters messages on "/data").
    path: "/data",

    // The notification is required on Android to keep the communication service running in the background.
    notificationTitle: 'Wearable example',
    notificationText: 'Listening for watch messages'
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
    console.log('Running cordova-' + cordova.platformId + '@' + cordova.version);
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
            throw "Wearable API not supported on this device";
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
        if (evt && evt.event === 'isPairedChanged') {
            prependToWatchLog('Pairing state: ' + (evt.value ? 'paired' : 'not paired'), evt.value ? 'info' : 'error');
        } else if (evt && evt.event === 'isConnectedChanged') {
            previousConnectivityState = evt.value;
            prependToWatchLog('Connection state: ' + (evt.value ? 'connected' : 'not connected'), evt.value ? 'info' : 'error');
        } else if (evt && evt.event === 'sessionReachabilityDidChange') {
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
        await Wearable.setState("alpha", isSelected);
        prependToWatchLog('Set UI button state alpha=' + isSelected);
    } catch (err) {
        // Fallback to message send if state API not available
        await sendSelectionState("alpha", isSelected);
    }
}

async function onPressBeta(e){
    const $button = $(e.currentTarget);
    $button.toggleClass("selected");
    const isSelected = $button.hasClass("selected");
    try {
        await Wearable.setState("beta", isSelected);
        prependToWatchLog('Set UI button state beta=' + isSelected);
    } catch (err) {
        await sendSelectionState("beta", isSelected);
    }
}

async function onPressMessage(e){
    // Send a simple phone-originated message to the watch
    const payload = { message: "message from phone app" };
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
        if (stateEvent && typeof stateEvent === 'object' && stateEvent.event === 'stateChanged' && stateEvent.state) {
            const state = stateEvent.state;
            if (state.alpha !== undefined) {
                const alphaBool = !!state.alpha;
                if (alphaBool) $('#alpha').addClass('selected'); else $('#alpha').removeClass('selected');
            }
            if (state.beta !== undefined) {
                const betaBool = !!state.beta;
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
    if(!await Wearable.isSupported()){
        prependToWatchLog('Wearable API not supported on this device', 'error');
        return;
    }
    if(!await Wearable.isPaired()){
        prependToWatchLog('No paired WearOS device found', 'error');
        return;
    }
    if(!await Wearable.isConnected()){
        prependToWatchLog('Not connected to a WearOS device with watch app installed', 'error');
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
