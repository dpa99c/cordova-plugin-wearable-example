import SwiftUI

struct StateView: View {
    @StateObject private var vm = StateViewModel()

    var body: some View {
        VStack(spacing: 12) {
            Button(action: {
                vm.setAlpha(!vm.alphaSelected)
            }) {
                Text("Alpha")
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 8)
            }
            .buttonStyle(ToggleButtonStyle(isSelected: vm.alphaSelected))

            Button(action: {
                vm.setBeta(!vm.betaSelected)
            }) {
                Text("Beta")
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 8)
            }
            .buttonStyle(ToggleButtonStyle(isSelected: vm.betaSelected))
        }
        .padding()
    }
}

struct ToggleButtonStyle: ButtonStyle {
    let isSelected: Bool
    
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .foregroundColor(isSelected ? .white : .blue)
            .background(
                RoundedRectangle(cornerRadius: 8)
                    .fill(isSelected ? Color.blue : Color.clear)
            )
            .overlay(
                RoundedRectangle(cornerRadius: 8)
                    .stroke(Color.blue, lineWidth: 2)
            )
            .opacity(configuration.isPressed ? 0.7 : 1.0)
    }
}

struct StateView_Previews: PreviewProvider {
    static var previews: some View {
        StateView()
    }
}
