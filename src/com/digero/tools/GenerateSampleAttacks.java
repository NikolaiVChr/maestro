package com.digero.tools;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;

import com.digero.common.abc.LotroInstrument;

// generates LotroInstrumentSampleAttack.java from the sample wavs, run from the project root
// usage: GenerateSampleAttacks [sample dir] [output java file]
public class GenerateSampleAttacks {
	private static final int WINDOW_MS = 2;
	private static final double ONSET_DB = -20;
	private static final int FIRST_NOTE = 36;
	private static final int LAST_NOTE = 72;
	// drones loop and are not melodic
	private static final int BAGPIPE_FIRST_NOTE = 48;

	// adjust is picked by ear, note id -> how much of the measured lag to fix
	private record Samples(LotroInstrument instrument, String filePrefix, int firstNote, Map<Integer, Double> adjust) {
	}

	private static final Samples[] SAMPLES = {
			new Samples(LotroInstrument.BARDIC_FIDDLE, "bardic_fiddle", FIRST_NOTE,
					Map.of(58, 1.0, 66, 1.0, 68, 0.5, 69, 0.5)),
			// 48 and 62 are partly a longer attack
			new Samples(LotroInstrument.BASIC_BAGPIPE, "bagpipe", BAGPIPE_FIRST_NOTE,
					Map.of(48, 0.5, 50, 1.0, 62, 0.5)),
			new Samples(LotroInstrument.BASIC_BASSOON, "basic_bassoon", FIRST_NOTE,
					Map.of(36, 1.0, 40, 1.0)),
			new Samples(LotroInstrument.BASIC_CLARINET, "clarinet", FIRST_NOTE,
					Map.of(62, 1.0)),
			new Samples(LotroInstrument.BASIC_FIDDLE, "basic_fiddle", FIRST_NOTE,
					Map.of(39, 1.0, 46, 1.0, 47, 0.6, 48, 1.0)),
			new Samples(LotroInstrument.BASIC_FLUTE, "flute", FIRST_NOTE,
					Map.of(36, 1.0, 38, 1.0, 45, 1.0, 56, 1.0, 69, 1.0, 70, 1.0)),
			new Samples(LotroInstrument.BASIC_PIBGORN, "pibgorn", FIRST_NOTE,
					Map.of(36, 1.0, 37, 1.0, 46, 1.0)),
			// 69 starts on time and swells slowly, the full lag sounds early
			new Samples(LotroInstrument.LONELY_MOUNTAIN_FIDDLE, "lonely_fiddle", FIRST_NOTE,
					Map.of(52, 1.0, 64, 1.0, 69, 0.25, 72, 1.0)), };

	public static void main(String[] args) throws Exception {
		File sampleDir = new File(args.length > 0 ? args[0] : "audio/LotroInstruments");
		File output = new File(args.length > 1 ? args[1]
				: "src/com/digero/common/abc/LotroInstrumentSampleAttack.java");

		StringBuilder table = new StringBuilder();
		for (Samples samples : SAMPLES) {
			String entries = getLags(samples, sampleDir).entrySet().stream()
					.map(e -> "entry(" + e.getKey() + ", " + e.getValue() + ")").collect(Collectors.joining(", "));
			table.append("\t\tm.put(LotroInstrument.").append(samples.instrument.name()).append(", Map.ofEntries(\n\t\t\t\t")
					.append(entries).append("));\n");
		}
		Files.writeString(output.toPath(), TEMPLATE.replace("%TABLE%", table), StandardCharsets.UTF_8);
		System.out.print(table);
	}

	// lags are measured against the median of the samples that are not adjusted
	private static Map<Integer, Long> getLags(Samples samples, File sampleDir) throws Exception {
		Map<Integer, Integer> onsets = new TreeMap<>();
		for (int id = samples.firstNote; id <= LAST_NOTE; id++)
			onsets.put(id, getOnsetMillis(new File(sampleDir, samples.filePrefix + "_" + id + ".wav")));
		double reference = median(onsets.entrySet().stream().filter(e -> !samples.adjust.containsKey(e.getKey()))
				.mapToInt(Map.Entry::getValue).toArray());
		Map<Integer, Long> lags = new TreeMap<>();
		samples.adjust.forEach((id, scale) -> lags.put(id, Math.round((onsets.get(id) - reference) * scale)));
		return lags;
	}

	private static double median(int[] values) {
		Arrays.sort(values);
		int mid = values.length / 2;
		return values.length % 2 == 1 ? values[mid] : (values[mid - 1] + values[mid]) / 2.0;
	}

	// when the sample first gets within ONSET_DB of its loudest window
	private static int getOnsetMillis(File wav) throws IOException, UnsupportedAudioFileException {
		double[] rms;
		try (AudioInputStream in = AudioSystem.getAudioInputStream(wav)) {
			AudioFormat format = in.getFormat();
			if (format.getEncoding() != AudioFormat.Encoding.PCM_SIGNED || format.getSampleSizeInBits() != 16
					|| format.isBigEndian())
				throw new UnsupportedAudioFileException(wav + " is not 16 bit pcm");
			byte[] data = in.readAllBytes();
			int channels = format.getChannels();
			int window = (int) (format.getSampleRate() * WINDOW_MS / 1000);
			rms = new double[data.length / (2 * channels) / window];
			for (int w = 0; w < rms.length; w++) {
				double sum = 0;
				for (int frame = w * window; frame < (w + 1) * window; frame++) {
					double mono = 0;
					for (int c = 0; c < channels; c++) {
						int i = 2 * (frame * channels + c);
						mono += (short) ((data[i] & 0xFF) | (data[i + 1] << 8));
					}
					mono /= channels;
					sum += mono * mono;
				}
				rms[w] = Math.sqrt(sum / window);
			}
		}
		double threshold = Arrays.stream(rms).max().orElseThrow() * Math.pow(10, ONSET_DB / 20);
		int onset = 0;
		while (rms[onset] < threshold)
			onset++;
		return onset * WINDOW_MS;
	}

	private static final String TEMPLATE = """
			package com.digero.common.abc;

			import static java.util.Map.entry;

			import java.util.EnumMap;
			import java.util.Map;

			// generated by com.digero.tools.GenerateSampleAttacks, do not edit by hand
			// entry(note id, ms) for samples picked by ear, how much later they sound than the instrument's other samples
			public final class LotroInstrumentSampleAttack {
				private static final Map<LotroInstrument, Map<Integer, Integer>> LAG_MS = build();

				private LotroInstrumentSampleAttack() {
				}

				public static boolean hasLags(LotroInstrument instrument) {
					return instrument == LotroInstrument.STUDENT_FIDDLE || LAG_MS.containsKey(instrument);
				}

				public static long getLagMicros(LotroInstrument instrument, int noteId) {
					// student's fiddle plays basic fiddle samples above its flubs
					if (instrument == LotroInstrument.STUDENT_FIDDLE && noteId > AbcConstants.STUDENT_FIDDLE_LAST_FLUB_NOTE_ID)
						instrument = LotroInstrument.BASIC_FIDDLE;
					Map<Integer, Integer> lags = LAG_MS.get(instrument);
					if (lags == null)
						return 0L;
					Integer ms = lags.get(noteId);
					return ms == null ? 0L : ms * 1000L;
				}

				private static Map<LotroInstrument, Map<Integer, Integer>> build() {
					Map<LotroInstrument, Map<Integer, Integer>> m = new EnumMap<>(LotroInstrument.class);
			%TABLE%\t\treturn m;
				}
			}
			""";
}
