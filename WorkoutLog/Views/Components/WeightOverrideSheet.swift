import SwiftUI

struct WeightOverrideSheet: View {
    @Environment(\.dismiss) private var dismiss

    let exerciseName: String
    let prescribedWeight: Double
    let unit: WeightUnit
    let stepIncrement: Double
    @Binding var actualWeight: Double

    @State private var textValue: String = ""

    var body: some View {
        NavigationStack {
            VStack(spacing: 24) {
                VStack(spacing: 6) {
                    Text(exerciseName)
                        .font(.headline)
                        .foregroundStyle(.secondary)
                    Text("Target: \(WeightFormatter.format(prescribedWeight, unit: unit))")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
                .padding(.top, 8)

                HStack(spacing: 16) {
                    Button {
                        adjust(by: -stepIncrement)
                    } label: {
                        Image(systemName: "minus")
                            .font(.title2.bold())
                            .frame(width: 56, height: 56)
                    }
                    .buttonStyle(.bordered)
                    .clipShape(Circle())

                    VStack(spacing: 4) {
                        TextField("0", text: $textValue)
                            .keyboardType(.decimalPad)
                            .multilineTextAlignment(.center)
                            .font(.system(size: 40, weight: .bold, design: .rounded))
                            .frame(width: 140)
                            .onChange(of: textValue) { _, newValue in
                                if let parsed = Double(newValue.replacingOccurrences(of: ",", with: ".")), parsed >= 0 {
                                    actualWeight = parsed
                                }
                            }
                        Text(unit.displayName)
                            .font(.subheadline.weight(.medium))
                            .foregroundStyle(.secondary)
                    }

                    Button {
                        adjust(by: stepIncrement)
                    } label: {
                        Image(systemName: "plus")
                            .font(.title2.bold())
                            .frame(width: 56, height: 56)
                    }
                    .buttonStyle(.bordered)
                    .clipShape(Circle())
                }

                HStack(spacing: 10) {
                    ForEach([-10.0, -5.0, 5.0, 10.0], id: \.self) { delta in
                        Button {
                            adjust(by: delta)
                        } label: {
                            Text(delta > 0 ? "+\(Int(delta))" : "\(Int(delta))")
                                .font(.subheadline.weight(.semibold))
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 10)
                        }
                        .buttonStyle(.bordered)
                    }
                }

                if abs(actualWeight - prescribedWeight) > 0.001 {
                    Button("Reset to Target (\(WeightFormatter.format(prescribedWeight, unit: unit)))") {
                        actualWeight = prescribedWeight
                        textValue = WeightFormatter.format(prescribedWeight)
                    }
                    .font(.subheadline.weight(.medium))
                }

                Spacer()
            }
            .padding(24)
            .navigationTitle("Adjust Weight")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") {
                        dismiss()
                    }
                    .fontWeight(.semibold)
                }
            }
            .onAppear {
                textValue = WeightFormatter.format(actualWeight)
            }
        }
        .presentationDetents([.medium])
    }

    private func adjust(by delta: Double) {
        let next = max(0, actualWeight + delta)
        actualWeight = next
        textValue = WeightFormatter.format(next)
    }
}
