package com.wb.tool;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * Generate verification code image for login.
 */
public class CaptchaGenerator {
	/**
	 * Default image width.
	 */
	private int width = 120;
	/**
	 * Default image height.
	 */
	private int height = 40;
	/**
	 * Default code count.
	 */
	private int codeCount = 6;
	/**
	 * Default line count.
	 */
	private int lineCount = 5;
	/**
	 * Captcha code.
	 */
	private String code = null;
	/**
	 * Image buffer.
	 */
	private BufferedImage bufferdImage;
	/**
	 * Code set.
	 */
	private char[] codeSequence = { 'A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'J', 'K', 'L', 'M', 'N', 'P', 'Q',
			'R', 'S', 'T', 'U', 'V', 'W', 'X', 'Y', 'Z', '2', '3', '4', '5', '6', '7', '8', '9' };

	/**
	 * Default constructor.
	 */
	public CaptchaGenerator() {
		createCode();
	}

	/**
	 * Constructor with width and height.
	 * @param width Image width.
	 * @param height Image height.
	 */
	public CaptchaGenerator(int width, int height) {
		this.width = width;
		this.height = height;
		createCode();
	}

	/**
	 * Constructor with width, height and codeCount.
	 * @param width Image width.
	 * @param height Image height.
	 * @param codeCount Code count.
	 */
	public CaptchaGenerator(int width, int height, int codeCount) {
		this.width = width;
		this.height = height;
		this.codeCount = codeCount;
		createCode();
	}

	/**
	 * Constructor with width, height, codeCount and lineCount.
	 * @param width Image width.
	 * @param height Image height.
	 * @param codeCount Code count.
	 * @param lineCount Line count.
	 */
	public CaptchaGenerator(int width, int height, int codeCount, int lineCount) {
		this.width = width;
		this.height = height;
		this.codeCount = codeCount;
		this.lineCount = lineCount;
		createCode();
	}

	/**
	 * Create image.
	 */
	private void createCode() {
		int i, x, y, fontHeight, red, green, blue, xs, ys, xe, ye, len, offset, ascent, descent, totalHeight;
		Graphics graphics;
		Random random;
		Font font;
		StringBuilder randomCode;
		String randStr;
		FontMetrics metrics;

		x = (int) Math.round((width * 0.9) / codeCount);
		offset = (int) Math.round(width * 0.05);
		fontHeight = (int) Math.round(height * 0.8);
		bufferdImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		graphics = bufferdImage.getGraphics();
		random = new Random();
		font = new Font("Courier New, Courier, Menlo, Monaco, monospace", Font.BOLD, fontHeight);
		graphics.setFont(font);
		graphics.setColor(Color.BLACK);
		metrics = graphics.getFontMetrics();
		ascent = metrics.getAscent();
		descent = metrics.getDescent();
		totalHeight = ascent + descent;
		y = (int) Math.round(height * 0.1) + (fontHeight - totalHeight) / 2 + ascent;
		for (i = 0; i < lineCount; i++) {
			xs = random.nextInt(width);
			ys = random.nextInt(height);
			xe = xs + random.nextInt(width / 2);
			ye = ys + random.nextInt(height / 2);
			red = random.nextInt(255);
			green = random.nextInt(255);
			blue = random.nextInt(255);
			graphics.setColor(new Color(red, green, blue));
			graphics.drawLine(xs, ys, xe, ye);
		}
		len = codeSequence.length;
		randomCode = new StringBuilder();
		for (i = 0; i < codeCount; i++) {
			randStr = String.valueOf(codeSequence[random.nextInt(len)]);
			red = random.nextInt(255);
			green = random.nextInt(255);
			blue = random.nextInt(255);
			graphics.setColor(new Color(red, green, blue));
			graphics.drawString(randStr, i * x + offset + (x - metrics.stringWidth(randStr)) / 2, y);
			randomCode.append(randStr);
		}
		code = randomCode.toString();
	}

	/**
	 * Get captcha image.
	 * @return Captcha image.
	 */
	public BufferedImage getImage() {
		return bufferdImage;
	}

	/**
	 * Get captcha code.
	 * @return Captcha code.
	 */
	public String getCode() {
		return code;
	}
}
