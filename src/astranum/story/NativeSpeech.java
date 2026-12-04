package astranum.story;

import astranum.story.VoiceService.Voice;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Renders speech with the operating system's own voices, so no extra libraries are needed:
 * Windows (System.Speech), macOS (say) and Linux (espeak-ng or espeak). Returns null when none is available.
 */
final class NativeSpeech {

    private static final String WINDOWS_SCRIPT = String.join("\r\n",
            "param([string]$TextFile, [string]$OutFile, [string]$Gender)",
            "Add-Type -AssemblyName System.Speech",
            "$text = Get-Content -Raw -Encoding UTF8 -LiteralPath $TextFile",
            "$synth = New-Object System.Speech.Synthesis.SpeechSynthesizer",
            "try { $synth.SelectVoiceByHints([System.Speech.Synthesis.VoiceGender]$Gender, [System.Speech.Synthesis.VoiceAge]::Adult) } catch { }",
            "$synth.Rate = 0",
            "$synth.SetOutputToWaveFile($OutFile)",
            "$synth.Speak($text)",
            "$synth.SetOutputToNull()",
            "$synth.Dispose()");

    private NativeSpeech() { }

    /** The audio bytes (WAV, or AIFF on macOS), or null when no engine could produce them. */
    static byte[] render(Voice voice, String text) {
        List<File> temps = new ArrayList<>();
        try {
            String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
            File txt = temp(".txt", temps);
            Files.writeString(txt.toPath(), text, StandardCharsets.UTF_8);
            boolean mac = os.contains("mac");
            File out = temp(mac ? ".aiff" : ".wav", temps);
            boolean ok;
            if (os.contains("win")) ok = windows(voice, txt, out, temps);
            else if (mac) ok = macos(voice, txt, out);
            else ok = linux(voice, txt, out);
            return ok && out.length() > 0 ? Files.readAllBytes(out.toPath()) : null;
        } catch (IOException e) {
            System.err.println("Speech engine error: " + e.getMessage());
            return null;
        } finally {
            for (File f : temps) f.delete();
        }
    }

    private static File temp(String suffix, List<File> temps) throws IOException {
        File f = File.createTempFile("astranum-", suffix);
        f.deleteOnExit();
        temps.add(f);
        return f;
    }

    private static boolean windows(Voice voice, File txt, File out, List<File> temps) throws IOException {
        File script = temp(".ps1", temps);
        Files.writeString(script.toPath(), WINDOWS_SCRIPT, StandardCharsets.UTF_8);
        String gender = voice == Voice.ELI ? "Male" : "Female";
        return run(List.of("powershell", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass",
                "-File", script.getAbsolutePath(),
                "-TextFile", txt.getAbsolutePath(),
                "-OutFile", out.getAbsolutePath(),
                "-Gender", gender));
    }

    private static boolean macos(Voice voice, File txt, File out) {
        String name = voice == Voice.ELI ? "Alex" : "Samantha";
        return run(List.of("say", "-v", name, "-o", out.getAbsolutePath(), "-f", txt.getAbsolutePath()));
    }

    private static boolean linux(Voice voice, File txt, File out) {
        String name = voice == Voice.ELI ? "en-us+m3" : "en-us+f3";
        for (String bin : new String[]{"espeak-ng", "espeak"}) {
            if (run(List.of(bin, "-v", name, "-w", out.getAbsolutePath(), "-f", txt.getAbsolutePath()))) {
                return true;
            }
        }
        return false;
    }

    private static boolean run(List<String> command) {
        try {
            Process p = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start();
            if (!p.waitFor(20, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                return false;
            }
            return p.exitValue() == 0;
        } catch (IOException e) {
            return false;            // the engine is not installed
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
