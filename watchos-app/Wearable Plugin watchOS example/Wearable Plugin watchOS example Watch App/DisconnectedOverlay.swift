import SwiftUI

struct DisconnectedOverlay: View {
    @State private var animate = false

    var body: some View {
        Image(systemName: "bolt.horizontal.circle")
            .font(.title2)
            .foregroundStyle(.secondary)
            .opacity(animate ? 0.4 : 1.0)
            .scaleEffect(animate ? 0.9 : 1.0)
            .onAppear {
                withAnimation(.easeInOut(duration: 1.0).repeatForever(autoreverses: true)) {
                    animate.toggle()
                }
            }
    }
}

struct DisconnectedOverlay_Previews: PreviewProvider {
    static var previews: some View {
        DisconnectedOverlay()
    }
}
