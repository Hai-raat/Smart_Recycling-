package simu.view;

import javafx.scene.paint.Color;
import simu.model.StationState;
import simu.model.WasteType;

/** Colours shared by the animation, the settings and the charts, so a material always has the same colour. */
public final class Palette {
	private Palette() { }

	// materials
	public static final Color PLASTIC = Color.web("#2f7de1");
	public static final Color PAPER = Color.web("#e3a21a");
	public static final Color GLASS = Color.web("#1f9d6b");
	public static final Color METAL = Color.web("#7b8794");
	public static final Color REJECT = Color.web("#d64545");

	// general
	public static final Color INK = Color.web("#1c2b25");
	public static final Color MUTED = Color.web("#64736c");
	public static final Color BACKGROUND = Color.web("#f3f7f4");
	public static final Color CARD = Color.WHITE;
	public static final Color PIPE = Color.web("#dbe6df");
	public static final Color BRAND = Color.web("#1e7a4c");

	// station states
	public static final Color IDLE = Color.web("#b5c2bb");
	public static final Color OK = Color.web("#22a55b");
	public static final Color WARN = Color.web("#ea8a00");
	public static final Color BAD = Color.web("#d64545");

	// used only by the old facility drawing; removed when FacilityView is redrawn
	@Deprecated public static final Color TEAL = Color.web("#3f86a8");
	@Deprecated public static final Color SORTING = Color.web("#6b7785");
	@Deprecated public static final Color ROAD = Color.web("#4b5864");
	@Deprecated public static final Color ROAD_LINE = Color.web("#a9b6c2");
	@Deprecated public static final Color CARD_BORDER = Color.web("#c9d4de");

	public static Color of(WasteType t) {
		switch (t) {
		case PLASTIC: return PLASTIC;
		case PAPER: return PAPER;
		case GLASS: return GLASS;
		case METAL: return METAL;
		default: return REJECT;
		}
	}

	/** Colour of a material by its ordinal number (0 = plastic ... 4 = contaminated). */
	public static Color of(int typeOrdinal) { return of(WasteType.values()[typeOrdinal]); }

	/** Colour that shows what a station is doing: green working, grey idle, orange waiting, red broken. */
	public static Color of(StationState s) {
		switch (s) {
		case PROCESSING: return OK;
		case BLOCKED: return WARN;
		case DOWN: return BAD;
		default: return IDLE;
		}
	}

	/** Web colour string such as #1e7a4c, for CSS styles. */
	public static String css(Color c) {
		return String.format("#%02x%02x%02x", (int) Math.round(c.getRed() * 255),
				(int) Math.round(c.getGreen() * 255), (int) Math.round(c.getBlue() * 255));
	}
}
