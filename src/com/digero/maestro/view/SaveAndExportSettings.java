package com.digero.maestro.view;

import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

public class SaveAndExportSettings {

	public boolean promptSaveNewSong = true;
	public boolean showExportFileChooser = false;
	public boolean skipSilenceAtStart = true;
	public boolean deleteMinimalNotes = false;
	public boolean useRestsInChords = false;
	public boolean attackCompensation = true;
    public boolean warnOnExportOfSamePartNames = true;
    public boolean reducedFilesize = false;
	public String defaultTiming = TimingMode.ORGANIC_SINGLESTAGE.settingsString;
	// public boolean showPruned = false;
	public boolean convertABCStringsToBasicAscii = true;
	public boolean countUpLyrics = false;
	public boolean lyricsTimestampEveryLine = false;

	private final Preferences prefs;



    public SaveAndExportSettings(Preferences prefs) {
		this.prefs = prefs;
		promptSaveNewSong = prefs.getBoolean("promptSaveNewSong", promptSaveNewSong);
		showExportFileChooser = prefs.getBoolean("showExportFileChooser", showExportFileChooser);
		skipSilenceAtStart = prefs.getBoolean("skipSilenceAtStart", skipSilenceAtStart);
		deleteMinimalNotes = prefs.getBoolean("deleteMinimalNotes", deleteMinimalNotes);
		defaultTiming = prefs.get("defaultTiming", defaultTiming);
        warnOnExportOfSamePartNames = prefs.getBoolean("warnOnExportOfSamePartNames", warnOnExportOfSamePartNames);
		useRestsInChords = prefs.getBoolean("useRestsInChords", useRestsInChords);
		attackCompensation = prefs.getBoolean("attackCompensation", attackCompensation);
		// showPruned = prefs.getBoolean("showPruned", showPruned);
		convertABCStringsToBasicAscii = prefs.getBoolean("convertABCStringsToBasicAscii",
				convertABCStringsToBasicAscii);
        reducedFilesize = false;//prefs.getBoolean("reducedFilesize", reducedFilesize);
		countUpLyrics = prefs.getBoolean("countUpLyrics", countUpLyrics);
		lyricsTimestampEveryLine = prefs.getBoolean("lyricsTimestampEveryLine", lyricsTimestampEveryLine);
	}

	public SaveAndExportSettings(SaveAndExportSettings that) {
		this.prefs = that.prefs;
		copyFrom(that);
	}

	public void copyFrom(SaveAndExportSettings that) {
		promptSaveNewSong = that.promptSaveNewSong;
		showExportFileChooser = that.showExportFileChooser;
		skipSilenceAtStart = that.skipSilenceAtStart;
		deleteMinimalNotes = that.deleteMinimalNotes;
		defaultTiming = that.defaultTiming;
		useRestsInChords = that.useRestsInChords;
		attackCompensation = that.attackCompensation;
        warnOnExportOfSamePartNames = that.warnOnExportOfSamePartNames;
		// showPruned = that.showPruned;
		convertABCStringsToBasicAscii = that.convertABCStringsToBasicAscii;
        reducedFilesize = that.reducedFilesize;
		countUpLyrics = that.countUpLyrics;
		lyricsTimestampEveryLine = that.lyricsTimestampEveryLine;
	}

	public void saveToPrefs() {
		prefs.putBoolean("promptSaveNewSong", promptSaveNewSong);
		prefs.putBoolean("showExportFileChooser", showExportFileChooser);
		prefs.putBoolean("skipSilenceAtStart", skipSilenceAtStart);
		prefs.putBoolean("deleteMinimalNotes", deleteMinimalNotes);
		prefs.put("defaultTiming", defaultTiming);
        prefs.putBoolean("warnOnExportOfSamePartNames", warnOnExportOfSamePartNames);
		prefs.putBoolean("useRestsInChords", useRestsInChords);
		prefs.putBoolean("attackCompensation", attackCompensation);
		// prefs.putBoolean("showPruned", showPruned);
		prefs.putBoolean("convertABCStringsToBasicAscii", convertABCStringsToBasicAscii);
        prefs.putBoolean("reducedFilesize", reducedFilesize);
		prefs.putBoolean("countUpLyrics", countUpLyrics);
		prefs.putBoolean("lyricsTimestampEveryLine", lyricsTimestampEveryLine);
	}

	public void restoreDefaults() {
		try {
			prefs.clear();
		} catch (BackingStoreException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}

		SaveAndExportSettings fresh = new SaveAndExportSettings(prefs);
		this.copyFrom(fresh);
	}

	public SaveAndExportSettings getCopy() {
		return new SaveAndExportSettings(this);
	}
}
