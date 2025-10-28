import Foundation

// Version used for LWW CRDT
public struct Version: Codable, Comparable {
    public let ts: Int64  // timestamp in milliseconds since epoch
    public let r: String  // replica ID for tie-breaking

    public init(ts: Int64, r: String) {
        self.ts = ts
        self.r = r
    }

    public static func < (lhs: Version, rhs: Version) -> Bool {
        if lhs.ts != rhs.ts { return lhs.ts < rhs.ts }
        return lhs.r < rhs.r
    }
}

// A JSON-like value representation that is Codable
public enum CodableValue: Codable {
    case null
    case bool(Bool)
    case number(Double)
    case string(String)
    case object([String: CodableValue])
    case array([CodableValue])

    // Helpers to convert from/to native Any (JSON-compatible) values
    public static func from(any: Any?) -> CodableValue {
        guard let any = any else { return .null }
    if any is NSNull { return .null }
        if let v = any as? Bool { return .bool(v) }
        if let v = any as? Int { return .number(Double(v)) }
        if let v = any as? Double { return .number(v) }
        if let v = any as? String { return .string(v) }
        if let v = any as? [Any] {
            return .array(v.map { CodableValue.from(any: $0) })
        }
        if let v = any as? [String: Any] {
            var obj: [String: CodableValue] = [:]
            for (k, val) in v {
                obj[k] = CodableValue.from(any: val)
            }
            return .object(obj)
        }
        // Fallback to string representation
        return .string(String(describing: any))
    }

    public func toAny() -> Any {
        switch self {
        case .null: return NSNull()
        case .bool(let b): return b
        case .number(let n): return n
        case .string(let s): return s
        case .array(let a): return a.map { $0.toAny() }
        case .object(let o):
            var dict: [String: Any] = [:]
            for (k, v) in o { dict[k] = v.toAny() }
            return dict
        }
    }

    // MARK: - Codable
    public init(from decoder: Decoder) throws {
        let container = try decoder.singleValueContainer()
        if container.decodeNil() { self = .null; return }
        if let b = try? container.decode(Bool.self) { self = .bool(b); return }
        if let n = try? container.decode(Double.self) { self = .number(n); return }
        if let s = try? container.decode(String.self) { self = .string(s); return }
        if let arr = try? container.decode([CodableValue].self) { self = .array(arr); return }
        if let obj = try? container.decode([String: CodableValue].self) { self = .object(obj); return }
        throw DecodingError.dataCorruptedError(in: container, debugDescription: "Unsupported JSON value")
    }

    public func encode(to encoder: Encoder) throws {
        var container = encoder.singleValueContainer()
        switch self {
        case .null:
            try container.encodeNil()
        case .bool(let b):
            try container.encode(b)
        case .number(let n):
            try container.encode(n)
        case .string(let s):
            try container.encode(s)
        case .array(let a):
            try container.encode(a)
        case .object(let o):
            try container.encode(o)
        }
    }
}

public struct StateEntry: Codable {
    public let path: String
    public let tombstone: Bool
    public let version: Version
    public let value: CodableValue?

    public init(path: String, tombstone: Bool, version: Version, value: CodableValue?) {
        self.path = path
        self.tombstone = tombstone
        self.version = version
        self.value = value
    }
}

public struct StateOp: Codable {
    public let type: String
    public let path: String
    public let version: Version
    public let value: CodableValue?
    public let opId: String
    public let ts: TimeInterval

    public init(type: String, path: String, version: Version, value: CodableValue?, opId: String = UUID().uuidString, ts: TimeInterval = Date().timeIntervalSince1970) {
        self.type = type
        self.path = path
        self.version = version
        self.value = value
        self.opId = opId
        self.ts = ts
    }
}
