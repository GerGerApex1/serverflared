package me.gergerapex1.serverflared.cloudflared.binaries;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import me.gergerapex1.serverflared.Constants;

public class BinaryHandler {
    private static final String WINDOWS_FIND_COMMAND = "where";
    private static final String UNIX_FIND_COMMAND = "which";
    private static final String CLOUDFLARED_EXE = "cloudflared.exe";
    private static final long DISCOVERY_TIMEOUT_SECONDS = 10L;

    public static boolean checkCloudflaredVersion(String path) {
        if (path == null || path.trim().isEmpty()) {
            return false;
        }
        Process process = null;
        try {
            process = new ProcessBuilder(path, "--version")
                .redirectErrorStream(true)
                .start();

            boolean sawCloudflared = false;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    Constants.LOG.debug("cloudflared version: {}", line);
                    if (line.toLowerCase(Locale.ROOT).contains(Constants.CLOUDFLARED_BINARY_NAME)) {
                        sawCloudflared = true;
                    }
                }
            }
            boolean finished = process.waitFor(DISCOVERY_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                Constants.LOG.warn("Timed out checking cloudflared version for '{}'", path);
                return false;
            }
            return sawCloudflared && process.exitValue() == 0;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            if (process != null) {
                process.destroyForcibly();
            }
            Constants.LOG.warn("Interrupted while checking cloudflared version", e);
        } catch (IOException e) {
            Constants.LOG.error("Failed to check cloudflared version", e);
        }
        return false;
    }

    public static boolean binaryExistInPath() {
        String findCommand = isWindows() ? WINDOWS_FIND_COMMAND : UNIX_FIND_COMMAND;
        Process process = null;

        try {
            process = new ProcessBuilder(findCommand, Constants.CLOUDFLARED_BINARY_NAME)
                .redirectErrorStream(true)
                .start();

            boolean foundValid = false;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (isValidCloudflaredPath(line, findCommand)) {
                        foundValid = true;
                    }
                }
            }
            boolean finished = process.waitFor(DISCOVERY_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                Constants.LOG.warn("Timed out checking if cloudflared exists in PATH");
                return false;
            }
            return foundValid && process.exitValue() == 0;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            if (process != null) {
                process.destroyForcibly();
            }
            Constants.LOG.warn("Interrupted while checking if binary exists in PATH", e);
        } catch (IOException e) {
            Constants.LOG.error("Failed to check if binary exists in PATH", e);
        }
        return false;
    }

    private static boolean isWindows() {
        return System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
    }

    private static boolean isValidCloudflaredPath(String path, String findCommand) {
        if (path == null) {
            return false;
        }
        String trimmed = path.trim();
        if (trimmed.isEmpty()) {
            return false;
        }
        if (WINDOWS_FIND_COMMAND.equals(findCommand)) {
            Constants.LOG.debug("Windows system, using where command");
            return trimmed.toLowerCase(Locale.ROOT).endsWith(CLOUDFLARED_EXE) && isExistingRegularFile(trimmed);
        } else {
            Constants.LOG.debug("Linux/Mac system, using which command");
            return (trimmed.equals(Constants.CLOUDFLARED_BINARY_NAME)
                || trimmed.endsWith("/" + Constants.CLOUDFLARED_BINARY_NAME))
                && isExistingRegularFile(trimmed);
        }
    }

    private static boolean isExistingRegularFile(String path) {
        try {
            return Files.isRegularFile(Paths.get(path));
        } catch (InvalidPathException e) {
            return false;
        }
    }
}
