import SwiftUI

struct ReceivedMessage: Identifiable {
    let id = UUID()
    let text: String
}

struct ReceivedMessageAlertModifier: ViewModifier {
    @Binding var message: String?

    func body(content: Content) -> some View {
        // Map String? to ReceivedMessage? for alert(item:)
        let wrappedBinding = Binding<ReceivedMessage?>(
            get: {
                if let txt = message {
                    return ReceivedMessage(text: txt)
                }
                return nil
            },
            set: { newWrapped in
                message = newWrapped?.text
            }
        )

        return content.alert(item: wrappedBinding) { wrapped in
            Alert(title: Text("Message received"), message: Text(wrapped.text), dismissButton: .default(Text("OK")))
        }
    }
}

extension View {
    func receivedMessageAlert(message: Binding<String?>) -> some View {
        modifier(ReceivedMessageAlertModifier(message: message))
    }
}
