public class CostasLoop {
    // Loop parameters (tuned for stability and convergence)
    private double loopBandwidth = 0.01;  // Normalized bandwidth (0.001-0.05 for MEO SNR)
    private double zeta = 0.707;  // Damping factor for second-order loop (standard for PLLs)
    private double prevError = 0;  // Previous phase error for derivative term
    private double integrator = 0;  // Integral term for loop filter
    private double phaseEstimate = 0;  // Current estimated carrier phase

    // Second-order loop filter: Combines proportional, integral, and derivative terms
    // Output adjusts NCO (Numerically Controlled Oscillator) phase
    private double loopFilter(double error) {
        // Proportional term: Scales error for immediate correction
        double proportional = (4 * zeta * loopBandwidth) * error;
        // Integral term: Accumulates error for steady-state correction
        integrator += (4 * loopBandwidth * loopBandwidth / (4 * zeta)) * error;
        // Derivative term: Responds to error rate of change (optional for stability)
        double derivative = (8 * zeta * loopBandwidth) * (error - prevError);
        prevError = error;
        // Total phase update
        return proportional + integrator + derivative;
    }

    // Process one IQ sample: Demodulate, compute phase error, update phase
    public Complex process(Complex sample) {
        // Demodulate: Rotate sample by negative of estimated phase
        // I = Re{s * exp(-j * φ_est)}, Q = Im{s * exp(-j * φ_est)}
        double i = sample.real * Math.cos(phaseEstimate) + sample.imag * Math.sin(phaseEstimate);
        double q = -sample.real * Math.sin(phaseEstimate) + sample.imag * Math.cos(phaseEstimate);

        // Phase error for BPSK: sign(I) * Q (Q should be zero when locked)
        // For QPSK, use (sign(I) * Q - sign(Q) * I)
        double error = Math.signum(i) * q;

        // Update phase estimate using loop filter output
        double phaseUpdate = loopFilter(error);
        phaseEstimate += phaseUpdate;
        // Normalize phase to [-π, π]
        phaseEstimate = phaseEstimate % (2 * Math.PI);

        // Output: Hard decision on I for BPSK (1 or -1)
        return new Complex(Math.signum(i), 0);
    }

    public static void main(String[] args) {
        CostasLoop loop = new CostasLoop();
        // Simulate BPSK signal with phase offset and oversampling
        double fs = 10000;  // Sample rate: 10 kHz
        double symbolRate = 1000;  // Symbol rate: 1 kHz
        double samplesPerSymbol = fs / symbolRate;  // 10 samples per symbol
        int nSymbols = 100;  // Number of symbols to simulate
        double phaseOffset = Math.PI / 4;  // Initial carrier phase error (45 deg)
        int totalSamples = (int) (nSymbols * samplesPerSymbol);

        int bitErrors = 0;
        // Generate BPSK signal: ±1 modulated with phase offset
        for (int sym = 0; sym < nSymbols; sym++) {
            int bit = (sym % 2 == 0) ? 1 : -1;  // Alternating bits for simplicity
            for (int s = 0; s < samplesPerSymbol; s++) {
                // Approximate raised cosine pulse shape for smooth transitions
                double t = s / (double) samplesPerSymbol;
                double pulse = Math.sin(Math.PI * t);
                // BPSK modulation: ±1 mapped to 0 or π phase
                double phase = phaseOffset + 2 * Math.PI * (bit > 0 ? 0 : Math.PI);
                // Generate complex sample
                Complex sample = new Complex(pulse * Math.cos(phase), pulse * Math.sin(phase));
                // Process sample through Costas loop
                Complex demod = loop.process(sample);
                // Check mid-symbol decision for error
                if (s == samplesPerSymbol / 2 && Math.signum(demod.real) != bit) {
                    bitErrors++;
                }
            }
        }
        // Compute and print bit error rate
        System.out.println("Bit error rate: " + (bitErrors / (double) nSymbols));
    }
}