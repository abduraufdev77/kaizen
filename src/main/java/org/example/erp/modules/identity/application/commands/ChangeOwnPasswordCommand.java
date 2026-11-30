package org.example.erp.modules.identity.application.commands;

/** The signed-in user changes their own password; the current one proves it is really them. */
public record ChangeOwnPasswordCommand(String username, String currentPassword, String newPassword) {}
