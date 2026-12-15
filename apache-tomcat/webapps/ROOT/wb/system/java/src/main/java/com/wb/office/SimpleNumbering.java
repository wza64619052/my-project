package com.wb.office;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;

import org.apache.poi.xwpf.usermodel.XWPFAbstractNum;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFNum;
import org.apache.poi.xwpf.usermodel.XWPFNumbering;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTAbstractNum;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTLvl;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTNum;

/**
 * Simple numbering context.
 */
public class SimpleNumbering {
	private Map<String, Integer> counterMap = new HashMap<>();
	private XWPFNumbering numbering;

	public SimpleNumbering(XWPFDocument doc) {
		this.numbering = doc.getNumbering();
	}

	/**
	 * Get prefix from paragraph.
	 * @param para paragraph object.
	 * @return prefix text.
	 */
	public String getPrefix(XWPFParagraph para) {
		BigInteger numId = para.getNumID();
		BigInteger ilvl = para.getNumIlvl();

		if (numId == null || ilvl == null || numbering == null) {
			return "";
		}
		XWPFNum num = numbering.getNum(numId);
		if (num == null)
			return "";
		CTNum ctNum = num.getCTNum();
		BigInteger absNumId = ctNum.getAbstractNumId().getVal();
		XWPFAbstractNum absNum = numbering.getAbstractNum(absNumId);
		if (absNum == null)
			return "";
		CTAbstractNum ctAbs = absNum.getCTAbstractNum();
		CTLvl[] lvls = ctAbs.getLvlArray();
		int lvlIdx = ilvl.intValue();
		if (lvlIdx >= lvls.length)
			return "";
		CTLvl lvl = lvls[lvlIdx];
		String lvlText = lvl.getLvlText().getVal();
		int start = lvl.getStart().getVal().intValue();
		String key = numId + "_" + lvlIdx;
		int current = counterMap.getOrDefault(key, start - 1) + 1;

		counterMap.put(key, current);
		return lvlText.replace("%1", String.valueOf(current)) + " ";
	}
}
