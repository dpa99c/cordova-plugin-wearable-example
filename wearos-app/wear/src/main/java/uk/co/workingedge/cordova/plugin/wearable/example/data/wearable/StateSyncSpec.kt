package uk.co.workingedge.cordova.plugin.wearable.example.data.wearable

object StateSyncSpec {
    const val STATE_SEGMENT = "/state"
    const val OP_SEGMENT = "/op"
    const val SNAPSHOT_SEGMENT = "/snapshot"
    const val ACK_SEGMENT = "/ack"

    object JsonKeys {
        const val TYPE = "type"
        const val PATH = "path"
        const val VALUE = "value"
        const val VERSION = "version"
        const val OP_ID = "opId"
        const val TS = "ts"
        const val JSON = "json"

        const val FROM_REPLICA = "fromReplica"
        const val EPOCH = "epoch"
        const val ENTRIES = "entries"
        const val TOMBSTONE = "tombstone"

        const val SEEN = "seen"
        const val REQUEST_SNAPSHOT = "requestSnapshot"

        const val C = "c"
        const val R = "r"
    }

    object OpType {
        const val PUT = "put"
        const val DEL = "del"
    }
}
