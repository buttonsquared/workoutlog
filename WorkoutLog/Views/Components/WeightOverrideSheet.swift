import SwiftUI

struct WeightOverrideSheet: View {
    @Environment(\.dismiss) private var dismiss

    let exerciseName: String
    let prescribedWeight: Double
    let unit: WeightUnit
    let stepIncrement: Double
    @Binding var actualWeight: Double

    @State private var textValue: String = ""
    @FocusState private var fieldFocused: Bool

    private var isOverridden: Bool {
        abs(actualWeight - prescribedWeight) > 0.001
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 16) {
                weightCard
                quickAdjustRow
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .background(Color(.systemGroupedBackground))
            .safeAreaInset(edge: .bottom) { doneButton }
            .navigationTitle(exerciseName)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItemGroup(placement: .keyboard) {
                    Spacer()
                    Button("Done") { fieldFocused = false }
                        .fontWeight(.semibold)
                }
            }
            .onAppear {
                textValue = WeightFormatter.format(actualWeight)
            }
        }
        .presentationDetents([.medium, .large])
        .presentationCornerRadius(22)
    }

    // MARK: - Sections

    private var weightCard: some View {
        VStack(spacing: 14) {
            Text("ADJUST WEIGHT")
                .font(.caption.weight(.bold))
                .tracking(1)
                .foregroundStyle(Color.accentColor)

            HStack(spacing: 12) {
                stepButton(systemImage: "minus") { adjust(by: -stepIncrement) }

                VStack(spacing: 0) {
                    TextField("0", text: $textValue)
                        .accessibilityIdentifier("override-weight-field")
                        .keyboardType(.decimalPad)
                        .multilineTextAlignment(.center)
                        .font(.system(size: 56, weight: .bold, design: .rounded).monospacedDigit())
                        .focused($fieldFocused)
                        .onChange(of: textValue) { _, newValue in
                            if let parsed = Double(newValue.replacingOccurrences(of: ",", with: ".")), parsed >= 0 {
                                actualWeight = parsed
                            }
                        }
                    Text(unit.displayName)
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(.secondary)
                }
                .frame(maxWidth: .infinity)

                stepButton(systemImage: "plus") { adjust(by: stepIncrement) }
            }

            HStack(spacing: 8) {
                if isOverridden {
                    Label("Target \(WeightFormatter.format(prescribedWeight, unit: unit))", systemImage: "scope")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(Color.accentColor)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 5)
                        .background(Color.accentColor.opacity(0.14), in: Capsule())

                    Button {
                        actualWeight = prescribedWeight
                        textValue = WeightFormatter.format(prescribedWeight)
                    } label: {
                        Label("Reset", systemImage: "arrow.uturn.backward")
                            .font(.caption.weight(.semibold))
                            .padding(.horizontal, 10)
                            .padding(.vertical, 5)
                            .background(Color(.tertiarySystemFill), in: Capsule())
                    }
                    .buttonStyle(.plain)
                    .foregroundStyle(Color.accentColor)
                } else {
                    Label("On target", systemImage: "checkmark.circle.fill")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.green)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 5)
                        .background(Color.green.opacity(0.14), in: Capsule())
                }
            }
            .animation(.easeInOut(duration: 0.15), value: isOverridden)
        }
        .frame(maxWidth: .infinity)
        .padding(18)
        .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 22, style: .continuous))
    }

    private var quickAdjustRow: some View {
        HStack(spacing: 8) {
            ForEach([-10.0, -5.0, 5.0, 10.0], id: \.self) { delta in
                Button {
                    adjust(by: delta)
                } label: {
                    Text(delta > 0 ? "+\(Int(delta))" : "\(Int(delta))")
                        .font(.subheadline.weight(.semibold).monospacedDigit())
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                        .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                }
                .buttonStyle(.plain)
                .foregroundStyle(delta < 0 ? Color.orange : Color.accentColor)
                .accessibilityIdentifier("quick-\(Int(delta))")
            }
        }
    }

    private var doneButton: some View {
        Button {
            dismiss()
        } label: {
            Label("Done", systemImage: "checkmark")
                .font(.title3.weight(.semibold))
                .frame(maxWidth: .infinity)
                .frame(height: 58)
                .foregroundStyle(.white)
                .background(Color.accentColor, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("override-done")
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
        .background(Color(.systemGroupedBackground))
    }

    private func stepButton(systemImage: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: systemImage)
                .font(.title2.weight(.bold))
                .foregroundStyle(Color.accentColor)
                .frame(width: 56, height: 56)
                .background(Color(.tertiarySystemFill), in: Circle())
        }
        .buttonStyle(.plain)
    }

    private func adjust(by delta: Double) {
        let next = max(0, actualWeight + delta)
        actualWeight = next
        textValue = WeightFormatter.format(next)
    }
}
