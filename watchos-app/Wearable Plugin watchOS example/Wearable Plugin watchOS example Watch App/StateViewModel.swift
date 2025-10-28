import Foundation
import Combine

/// View model backing the State screen toggles.
/// - Owns a `StateStore`/`StateSync` pair and mirrors changes into published properties.
final class StateViewModel: ObservableObject {
    @Published var alphaSelected: Bool
    @Published var betaSelected: Bool

    private let store: StateStore
    private let sync: StateSync
    private var cancellables = Set<AnyCancellable>()
    private let notificationName = Notification.Name("WearableStateChanged")

    init(store: StateStore = StateStore(), syncFactory: ((StateStore) -> StateSync)? = nil) {
        self.store = store
        self.sync = syncFactory?(store) ?? StateSync(store: store)

        let materialized = store.materialize()
        self.alphaSelected = (materialized["alpha"] as? Bool) ?? false
        self.betaSelected = (materialized["beta"] as? Bool) ?? false

        sync.start()

        // Listen for app-resume notifications and request an immediate snapshot send
        NotificationCenter.default.publisher(for: Notification.Name("AppResumed"))
            .receive(on: DispatchQueue.main)
            .sink { [weak self] _ in
                guard let self = self else { return }
                Logger.debug("StateViewModel received AppResumed - bi-directional sync")
                // Send our snapshot to peer
                self.sync.sendSnapshot()
                // Request peer's snapshot
                self.sync.requestSnapshot()
            }
            .store(in: &cancellables)

        NotificationCenter.default.publisher(for: notificationName)
            .receive(on: DispatchQueue.main)
            .sink { [weak self] note in
                guard let self = self,
                      let info = note.userInfo as? [String: Any],
                      let path = info["path"] as? String else {
                    Logger.warn("StateViewModel received notification without path")
                    return
                }
                
                Logger.debug("StateViewModel received state change for path=\(path) value=\(info["value"] ?? "nil")")

                if path == "alpha" {
                    if let value = info["value"] as? Bool {
                        Logger.debug("StateViewModel updating alphaSelected to \(value)")
                        self.alphaSelected = value
                    } else if let numValue = info["value"] as? NSNumber {
                        let boolValue = numValue.boolValue
                        Logger.debug("StateViewModel updating alphaSelected to \(boolValue) from NSNumber")
                        self.alphaSelected = boolValue
                    } else if let doubleValue = info["value"] as? Double {
                        let boolValue = doubleValue != 0
                        Logger.debug("StateViewModel updating alphaSelected to \(boolValue) from Double")
                        self.alphaSelected = boolValue
                    } else if let intValue = info["value"] as? Int {
                        let boolValue = intValue != 0
                        Logger.debug("StateViewModel updating alphaSelected to \(boolValue) from Int")
                        self.alphaSelected = boolValue
                    } else if (info["tombstone"] as? Bool) == true {
                        Logger.debug("StateViewModel updating alphaSelected to false (tombstone)")
                        self.alphaSelected = false
                    }
                } else if path == "beta" {
                    if let value = info["value"] as? Bool {
                        Logger.debug("StateViewModel updating betaSelected to \(value)")
                        self.betaSelected = value
                    } else if let numValue = info["value"] as? NSNumber {
                        let boolValue = numValue.boolValue
                        Logger.debug("StateViewModel updating betaSelected to \(boolValue) from NSNumber")
                        self.betaSelected = boolValue
                    } else if let doubleValue = info["value"] as? Double {
                        let boolValue = doubleValue != 0
                        Logger.debug("StateViewModel updating betaSelected to \(boolValue) from Double")
                        self.betaSelected = boolValue
                    } else if let intValue = info["value"] as? Int {
                        let boolValue = intValue != 0
                        Logger.debug("StateViewModel updating betaSelected to \(boolValue) from Int")
                        self.betaSelected = boolValue
                    } else if (info["tombstone"] as? Bool) == true {
                        Logger.debug("StateViewModel updating betaSelected to false (tombstone)")
                        self.betaSelected = false
                    }
                }
            }
            .store(in: &cancellables)
    }

    deinit {
        sync.stop()
    }

    func setAlpha(_ isSelected: Bool) {
        guard alphaSelected != isSelected else { return }
        alphaSelected = isSelected
        sync.setPath("alpha", value: isSelected)
    }

    func setBeta(_ isSelected: Bool) {
        guard betaSelected != isSelected else { return }
        betaSelected = isSelected
        sync.setPath("beta", value: isSelected)
    }
}
