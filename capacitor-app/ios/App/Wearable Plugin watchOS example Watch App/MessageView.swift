import SwiftUI

struct MessageView: View {
    @State private var sentCount = 0
    @State private var showConfirmation = false

    var body: some View {
        VStack(spacing: 12) {
            Text("Send a message to the phone")
                .multilineTextAlignment(.center)

            Button(action: sendMessage) {
                Text("Send")
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderedProminent)

            if showConfirmation {
                HStack(spacing: 8) {
                    Image(systemName: "checkmark.circle.fill")
                        .foregroundColor(.green)
                    Text("Sent")
                        .font(.footnote)
                }
                .transition(.opacity.combined(with: .scale))
            }
        }
        .padding()
        .animation(.easeInOut(duration: 0.25), value: showConfirmation)
    }

    private func sendMessage() {
        sentCount += 1
        let payload: [String: Any] = [
            "type": "message",
            "message": "Message from watch (\(sentCount))"
        ]
        WatchConnectClient.shared.sendMessage(payload)

        // show a brief confirmation
        showConfirmation = true
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.2) {
            withAnimation {
                showConfirmation = false
            }
        }
    }
}

struct MessageView_Previews: PreviewProvider {
    static var previews: some View {
        MessageView()
    }
}
