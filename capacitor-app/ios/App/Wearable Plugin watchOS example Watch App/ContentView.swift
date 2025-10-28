//
//  ContentView.swift
//  Wearable Plugin watchOS example Watch App
//
//  Created by Dave Alden on 13/10/2025.
//

import SwiftUI
import Combine

struct ContentView: View {
    @EnvironmentObject var appModel: AppViewModel
    @State private var selection: Int = 0

    var body: some View {
        TabView(selection: $selection) {
            StateView()
                .tabItem {
                    Label("State", systemImage: "switch.2")
                }
                .tag(0)

            MessageView()
                .tabItem {
                    Label("Message", systemImage: "message")
                }
                .tag(1)
        }
        .overlay(alignment: .topTrailing) {
            // Small connectivity indicator
            Circle()
                .foregroundColor(appModel.connected ? .green : .red)
                .frame(width: 10, height: 10)
                .padding(6)
        }
        .receivedMessageAlert(message: $appModel.receivedMessage)
    }
}

#Preview {
    ContentView().environmentObject(AppViewModel())
}
