package com.wb.tool;

import jakarta.mail.Authenticator;
import jakarta.mail.PasswordAuthentication;

/**
 * Password Authenticator.
 */
public class MailAuthenticator extends Authenticator {
	private String username;
	private String password;

	public MailAuthenticator(String username, String password) {
		this.username = username;
		this.password = password;
	}

	public PasswordAuthentication getPasswordAuthentication() {
		return new PasswordAuthentication(username, password);
	}
}