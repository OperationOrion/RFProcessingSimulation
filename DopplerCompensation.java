import java.util.Arrays;

// Simple class to handle complex numbers for IQ signal representation
class Complex {
    double real, imag;  // Real (I) and imaginary (Q) components
    Complex(double real, double imag) {
        this.real = real;
        this.imag = imag;
    }
    
    // Multiply two complex numbers: (a + bi)(c + di) = (ac - bd) + (ad + bc)i
    Complex multiply(Complex other) {
        return new Complex(real * other.real - imag * other.imag,
                           real * other.imag + imag * other.real);
    }
    
    // Compute magnitude: sqrt(I^2 + Q^2)
    double magnitude() {
        return Math.sqrt(real * real + imag * imag);
    }
    
    // Compute phase: atan2(Q, I), returns angle in radians
    double phase() {
        return Math.atan2(imag, real);
    }
}

public class DopplerCompensation {
    // Simulate Doppler shift by multiplying signal with a rotating phasor
    // s[n] = s0[n] * exp(j * 2π * fd * n / fs), where fd is Doppler freq, fs is sample rate
    public static Complex[] applyDoppler(Complex[] signal, double fd, double fs, int nSamples) {
        Complex[] dopplerShifted = new Complex[nSamples];
        // Phase increment per sample: 2π * fd / fs (radians/sample)
        double phaseIncrement = 2 * Math.PI * fd / fs;
        double currentPhase = 0;
        for (int n = 0; n < nSamples; n++) {
            // Create complex exponential: exp(jθ) = cos(θ) + j*sin(θ)
            double cosPhase = Math.cos(currentPhase);
            double sinPhase = Math.sin(currentPhase);
            // Apply Doppler by multiplying original signal with phasor
            dopplerShifted[n] = signal[n].multiply(new Complex(cosPhase, sinPhase));
            // Advance phase for next sample
            currentPhase += phaseIncrement;
        }
        return dopplerShifted;
    }

    // Estimate Doppler by averaging phase differences over a window
    // fd_est = (Δφ / (2π)) * fs / Δt, where Δφ is phase change over window
    public static double estimateDoppler(Complex[] signal, int windowSize, double fs) {
        double totalPhaseDiff = 0;
        int validPairs = 0;
        // Process signal in non-overlapping windows
        for (int i = 0; i < signal.length - windowSize; i += windowSize) {
            // Compute phase at start and end of window
            double phaseStart = signal[i].phase();
            double phaseEnd = signal[i + windowSize - 1].phase();
            // Calculate phase difference
            double phaseDiff = phaseEnd - phaseStart;
            // Unwrap phase to handle 2π discontinuities
            while (phaseDiff > Math.PI) phaseDiff -= 2 * Math.PI;
            while (phaseDiff < -Math.PI) phaseDiff += 2 * Math.PI;
            totalPhaseDiff += phaseDiff;
            validPairs++;
        }
        // Avoid division by zero
        if (validPairs == 0) return 0;
        // Average phase difference per window
        double avgPhaseDiff = totalPhaseDiff / validPairs;
        // Convert to frequency: fd = (Δφ / (2π)) * (fs / windowSize)
        return (avgPhaseDiff / (2 * Math.PI)) * (fs / windowSize);
    }

    // Compensate Doppler by multiplying with inverse phasor
    // s_corrected[n] = s[n] * exp(-j * 2π * fd_est * n / fs)
    public static Complex[] compensateDoppler(Complex[] signal, double fdEst, double fs) {
        int nSamples = signal.length;
        Complex[] compensated = new Complex[nSamples];
        // Negative phase increment to reverse Doppler effect
        double phaseIncrement = -2 * Math.PI * fdEst / fs;
        double currentPhase = 0;
        for (int n = 0; n < nSamples; n++) {
            // Create inverse phasor: exp(-jθ) = cos(-θ) + j*sin(-θ) = cos(θ) - j*sin(θ)
            double cosPhase = Math.cos(currentPhase);
            double sinPhase = Math.sin(currentPhase);
            // Multiply signal by inverse to remove Doppler
            compensated[n] = signal[n].multiply(new Complex(cosPhase, -sinPhase));
            currentPhase += phaseIncrement;
        }
        return compensated;
    }

    public static void main(String[] args) {
        // Simulate a baseband tone signal (e.g., after downconversion)
        int fs = 10000;  // Sample rate: 10 kHz, typical for baseband processing
        int nSamples = 1000;  // Number of samples
        double f0 = 100;  // Base frequency of signal (100 Hz tone)
        Complex[] original = new Complex[nSamples];
        // Generate a complex tone: exp(j * 2π * f0 * n / fs)
        for (int n = 0; n < nSamples; n++) {
            double phase = 2 * Math.PI * f0 * n / fs;
            original[n] = new Complex(Math.cos(phase), Math.sin(phase));
        }

        // Apply a realistic Doppler shift (500 Hz, within MEO range)
        double fd = 500;
        Complex[] received = applyDoppler(original, fd, fs, nSamples);

        // Estimate Doppler using phase-based method
        double fdEst = estimateDoppler(received, 100, fs);  // Window size: 100 samples
        System.out.println("Estimated Doppler: " + fdEst + " Hz (true: " + fd + ")");

        // Compensate for estimated Doppler
        Complex[] corrected = compensateDoppler(received, fdEst, fs);

        // Verify by estimating residual frequency (should be ~f0)
        double estCorrectedFreq = estimateDoppler(corrected, 100, fs) + f0;
        System.out.println("Corrected base freq: " + estCorrectedFreq + " Hz (true: " + f0 + ")");
    }
}