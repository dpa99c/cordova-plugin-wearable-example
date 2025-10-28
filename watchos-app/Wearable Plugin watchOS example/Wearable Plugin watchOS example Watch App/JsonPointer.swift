import Foundation

/// Lightweight JSON Pointer utility (RFC 6901-ish) for [String: Any] and [Any].
/// Supports token unescaping (~0 -> ~, ~1 -> /), dictionary navigation, and array indices.
/// Designed for small payloads used by the watch example; not a full-featured RFC implementation.
public enum JsonPointer {
    /// Decode a single token (~0 -> ~, ~1 -> /)
    private static func decodeToken(_ token: String) -> String {
        return token.replacingOccurrences(of: "~1", with: "/").replacingOccurrences(of: "~0", with: "~")
    }

    /// Split a pointer string into decoded tokens. Leading empty string (from leading '/') is ignored.
    public static func tokens(from pointer: String) -> [String] {
        guard !pointer.isEmpty else { return [] }
        let trimmed = pointer.hasPrefix("/") ? String(pointer.dropFirst()) : pointer
        if trimmed.isEmpty { return [] }
        return trimmed.split(separator: "/", omittingEmptySubsequences: false).map { decodeToken(String($0)) }
    }

    /// Get a value at `pointer` from a root document (must be a dictionary).
    public static func get(root: Any, pointer: String) -> Any? {
        let toks = tokens(from: pointer)
        var current: Any? = root
        for t in toks {
            guard let cur = current else { return nil }
            if let dict = cur as? [String: Any] {
                current = dict[t]
            } else if let arr = cur as? [Any] {
                if t == "-" { return nil }
                if let idx = Int(t), idx >= 0, idx < arr.count {
                    current = arr[idx]
                } else {
                    return nil
                }
            } else {
                return nil
            }
        }
        return current
    }

    /// Set a value at `pointer` into a root dictionary, creating intermediate dictionaries/arrays where reasonable.
    /// Returns true on success.
    @discardableResult
    public static func set(root: inout [String: Any], pointer: String, value: Any) -> Bool {
        var toks = tokens(from: pointer)
        // empty pointer means replace whole document — not supported here
        guard toks.count > 0 else { return false }

        // Navigate to parent
        var cur: Any = root
        var parents: [(parent: Any, key: String)] = []
        while toks.count > 1 {
            let t = toks.removeFirst()
            parents.append((parent: cur, key: t))

            if var dict = cur as? [String: Any] {
                if let next = dict[t] {
                    cur = next
                } else {
                    // create a dictionary child by default
                    let new: [String: Any] = [:]
                    dict[t] = new
                    // write back to its parent
                    if !writeBack(&root, parents: parents, newChild: new) { return false }
                    cur = new
                }
            } else if var arr = cur as? [Any] {
                if t == "-" {
                    // append empty object
                    let new: [String: Any] = [:]
                    arr.append(new)
                    if !writeBack(&root, parents: parents, newChild: arr) { return false }
                    cur = new
                } else if let idx = Int(t) {
                    if idx < 0 { return false }
                    if idx < arr.count {
                        cur = arr[idx]
                    } else if idx == arr.count {
                        // append
                        let new: [String: Any] = [:]
                        arr.append(new)
                        if !writeBack(&root, parents: parents, newChild: arr) { return false }
                        cur = new
                    } else {
                        return false
                    }
                } else {
                    return false
                }
            } else {
                return false
            }
        }

        // Now set on last token
        let last = toks.removeFirst()
        // write value into cur at `last`
        if var dict = cur as? [String: Any] {
            dict[last] = value
            // write back to root along parents chain
            parents.append((parent: cur, key: last))
            return writeBack(&root, parents: parents, newChild: dict)
        } else if var arr = cur as? [Any] {
            if last == "-" {
                arr.append(value)
                parents.append((parent: cur, key: last))
                return writeBack(&root, parents: parents, newChild: arr)
            }
            guard let idx = Int(last), idx >= 0 else { return false }
            if idx < arr.count {
                arr[idx] = value
                parents.append((parent: cur, key: last))
                return writeBack(&root, parents: parents, newChild: arr)
            } else if idx == arr.count {
                arr.append(value)
                parents.append((parent: cur, key: last))
                return writeBack(&root, parents: parents, newChild: arr)
            } else {
                return false
            }
        }

        return false
    }

    /// Remove the value at pointer from the root. Returns true if something was removed.
    @discardableResult
    public static func remove(root: inout [String: Any], pointer: String) -> Bool {
        var toks = tokens(from: pointer)
        guard toks.count > 0 else { return false }

        var cur: Any = root
        var parents: [(parent: Any, key: String)] = []
        while toks.count > 1 {
            let t = toks.removeFirst()
            parents.append((parent: cur, key: t))

            if let dict = cur as? [String: Any], let next = dict[t] {
                cur = next
            } else if let arr = cur as? [Any], let idx = Int(t), idx >= 0, idx < arr.count {
                cur = arr[idx]
            } else {
                return false
            }
        }

        let last = toks.removeFirst()
        if var dict = cur as? [String: Any] {
            if dict.removeValue(forKey: last) != nil {
                parents.append((parent: cur, key: last))
                return writeBack(&root, parents: parents, newChild: dict)
            }
            return false
        } else if var arr = cur as? [Any] {
            if last == "-" { return false }
            guard let idx = Int(last), idx >= 0, idx < arr.count else { return false }
            arr.remove(at: idx)
            parents.append((parent: cur, key: last))
            return writeBack(&root, parents: parents, newChild: arr)
        }

        return false
    }

    /// Helper that writes a modified child back through the parent chain into the root.
    /// `parents` is an array of (parentObjectBeforeTraversal, keyUsedToEnterChild) collected during the forward traversal.
    private static func writeBack(_ root: inout [String: Any], parents: [(parent: Any, key: String)], newChild: Any) -> Bool {
        // Walk parents in reverse, replacing the referenced key/index with newChild each time.
        var child: Any = newChild
        for pair in parents.reversed() {
            let key = pair.key
            let parent = pair.parent

            if var dict = parent as? [String: Any] {
                dict[key] = child
                child = dict
                continue
            } else if var arr = parent as? [Any] {
                if key == "-" { arr.append(child); child = arr; continue }
                guard let idx = Int(key), idx >= 0 else { return false }
                if idx < arr.count {
                    arr[idx] = child
                } else if idx == arr.count {
                    arr.append(child)
                } else {
                    return false
                }
                child = arr
                continue
            } else {
                return false
            }
        }

        // after folding, child should be the new root dictionary
        if let newRoot = child as? [String: Any] {
            root = newRoot
            return true
        }
        return false
    }
}
