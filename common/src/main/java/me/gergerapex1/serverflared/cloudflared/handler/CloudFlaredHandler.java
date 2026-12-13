package me.gergerapex1.serverflared.cloudflared.handler;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import me.gergerapex1.serverflared.Constants;
import me.gergerapex1.serverflared.ModPlatformInstance;
import me.gergerapex1.serverflared.cloudflared.binaries.BinaryHandler;
import me.gergerapex1.serverflared.cloudflared.binaries.Download;
import me.gergerapex1.serverflared.cloudflared.binaries.Platform;
import me.gergerapex1.serverflared.process.ProcessHandler;
import me.gergerapex1.serverflared.process.SubCommand;

public class CloudFlaredHandler {
    private final String binaryPath;
    private final ProcessHandler processHandler;
    private final AtomicReference<Process> activeAuthProcess = new AtomicReference<>(null);
    private final AtomicReference<CompletableFuture<Boolean>> activeAuthFuture = new AtomicReference<>(null);
    private static final Pattern URL_REGEX = Pattern.compile("^((https?|ftp)://|(www|ftp)\\.)?[a-z0-9-]+(\\.[a-z0-9-]+)+([/?].*)?$");
    // private static final Pattern TUNNEL_INFO_REGEX = Pattern.compile("^(?:NAME:\\s+([A-Za-z0-9_-]+)|ID:\\s+([0-9a-fA-F-]+)|CREATED:\\s+([\\dT:\\-Z]+))$\n");
    private static final Pattern TUNNEL_INFO_REGEX = Pattern.compile("^([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})\\s+(.+?)\\s+(\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z)(?:\\s+(.*))?$");
    private static final Pattern EXACT_UUID_REGEX = Pattern.compile(
        "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

    public CloudFlaredHandler(String binaryPath) {
        this.processHandler = new ProcessHandler(binaryPath);
        this.binaryPath = binaryPath;
    }
    public static CloudFlaredHandler createInstance() {
        if (BinaryHandler.binaryExistInPath()) {
            if (BinaryHandler.checkCloudflaredVersion(Constants.CLOUDFLARED_BINARY_NAME)) {
                return new CloudFlaredHandler(Constants.CLOUDFLARED_BINARY_NAME);
            }
        }

        return createInstanceFromDownloadedBinary();
    }

    private static CloudFlaredHandler createInstanceFromDownloadedBinary() {
        Path binariesFolder = createBinariesFolder();
        if (binariesFolder == null) {
            return null;
        }

        Platform osArch = Platform.detect();
        if (osArch == Platform.UNKNOWN) {
            Constants.LOG.error(
                "Unsupported OS/architecture ({} / {}) for automatic cloudflared download. "
                    + "Please install cloudflared manually and ensure it is available on PATH.",
                System.getProperty("os.name"),
                System.getProperty("os.arch")
            );
            return null;
        }

        String binaryName = buildBinaryName(osArch);

        Path existing = findExistingBinary(binariesFolder, osArch);
        if (existing != null) {
            setExecutableIfNeeded(existing, osArch);
            if (BinaryHandler.checkCloudflaredVersion(existing.toString())) {
                return new CloudFlaredHandler(existing.toString());
            }
            Constants.LOG.warn("Existing cloudflared binary '{}' failed verification; removing and re-downloading.", existing);
            try {
                Files.deleteIfExists(existing);
            } catch (IOException e) {
                Constants.LOG.warn("Failed to delete corrupt binary '{}': {}", existing, e.getMessage());
            }
        }

        boolean downloaded = Download.binary(binaryName, binaryName, binariesFolder.toString());
        if (!downloaded) {
            Constants.LOG.error("Failed to download cloudflared binary '{}'.", binaryName);
            return null;
        }
        Download.downloadLicense(binariesFolder.toString());
        if (osArch.isArchive()) {
            boolean extracted = extractMacBinary(binariesFolder, binaryName);
            try {
                Files.deleteIfExists(binariesFolder.resolve(binaryName));
            } catch (IOException ignored) {
            }
            if (!extracted) {
                Constants.LOG.error("Failed to extract macOS cloudflared archive '{}'.", binaryName);
                return null;
            }
        }

        Path after = findExistingBinary(binariesFolder, osArch);
        if (after != null) {
            setExecutableIfNeeded(after, osArch);
            if (BinaryHandler.checkCloudflaredVersion(after.toString())) {
                return new CloudFlaredHandler(after.toString());
            }
            Constants.LOG.error("Downloaded cloudflared binary '{}' failed version verification.", after);
            return null;
        }

        Constants.LOG.error("Cloudflared binary could not be located in '{}' after download.", binariesFolder);
        return null;
    }

    private static Path createBinariesFolder() {
        Path binariesFolder = Paths.get(ModPlatformInstance.xplat().getGameDirectory().toString(), Constants.BINARIES_DIR);
        if (Files.notExists(binariesFolder)) {
            try {
                Files.createDirectories(binariesFolder);
            } catch (Exception e) {
                Constants.LOG.error("Failed to create binaries folder", e);
                return null;
            }
        }
        return binariesFolder;
    }

    private static String buildBinaryName(Platform osArch) {
        return Constants.CLOUDFLARED_BINARY_NAME + "-" + osArch.getOs() + "-" +
               osArch.getArch() + osArch.getFileExtension();
    }

    private static boolean extractMacBinary(Path binariesFolder, String binaryName) {
        ProcessBuilder processBuilder = new ProcessBuilder(
            "tar", "-xzf",
            Paths.get(binariesFolder.toString(), binaryName).toString(),
            "-C", binariesFolder.toString()
        ).redirectErrorStream(true);
        Process process = null;
        try {
            process = processBuilder.start();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    Constants.LOG.debug("tar: {}", line);
                }
            }
            boolean finished = process.waitFor(60L, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                Constants.LOG.error("Timed out extracting macOS cloudflared archive '{}'.", binaryName);
                return false;
            }
            int exitCode = process.exitValue();
            if (exitCode != 0) {
                Constants.LOG.error("tar extraction failed with exit code {}", exitCode);
                return false;
            }
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            if (process != null) {
                process.destroyForcibly();
            }
            Constants.LOG.error("Interrupted while extracting Mac binary", e);
            return false;
        } catch (IOException e) {
            Constants.LOG.error("Failed to extract Mac binary", e);
            return false;
        }
    }
    private static Path findExistingBinary(Path binariesFolder, Platform osArch) {
        boolean expectExe = osArch != null && "windows".equals(osArch.getOs());
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(binariesFolder)) {
            for (Path p : stream) {
                if (!Files.isRegularFile(p)) {
                    continue;
                }
                String name = p.getFileName().toString().toLowerCase(Locale.ROOT);
                if (!name.startsWith(Constants.CLOUDFLARED_BINARY_NAME.toLowerCase(Locale.ROOT))) {
                    continue;
                }
                if (name.endsWith(".tgz") || name.endsWith(".tar.gz") || name.endsWith(".part") || name.endsWith(".tmp")) {
                    continue;
                }
                if (expectExe && !name.endsWith(".exe")) {
                    continue;
                }
                if (!expectExe && name.endsWith(".exe")) {
                    continue;
                }
                return p;
            }
        } catch (IOException e) {
            Constants.LOG.debug("Error while searching for existing binary", e);
        }
        return null;
    }
    private static void setExecutableIfNeeded(Path p, Platform osArch) {
        if (p == null) return;
        String os = System.getProperty("os.name").toLowerCase();
        if (os.contains("win")) return; // no posix perms on Windows

        try {
            Set<PosixFilePermission> perms = PosixFilePermissions.fromString("rwxr-xr-x");
            Files.setPosixFilePermissions(p, perms);
        } catch (UnsupportedOperationException | IOException e) {
            Constants.LOG.debug("Unable to set executable permission for {}", p, e);
        }
    }
    public Path getCloudflaredDirectory() {
        String userHome = getUserHome();
        String os = System.getProperty("os.name").toLowerCase();
        Path[] pathLocations = getCloudflaredPaths(userHome, os);

        for (Path p : pathLocations) {
            try {
                if (Files.exists(p)) {
                    Constants.LOG.debug("Cloudflared directory located at {}", p);
                    return p;
                }
            } catch (Exception e) {
                Constants.LOG.error("Failed to check cloudflared cert at {}", p, e);
            }
        }
        return null;
    }

    private static String getUserHome() {
        String userHome = System.getenv("USERPROFILE");
        if (userHome == null || userHome.isEmpty()) {
            userHome = System.getProperty("user.home");
        }
        return userHome;
    }

    private static Path[] getCloudflaredPaths(String userHome, String os) {
        Path userhomePath = Paths.get(userHome, Constants.CLOUDFLARED_DIR_NAME);

        if (os.contains("win")) {
            return new Path[]{userhomePath};
        } else {
            return new Path[]{
                userhomePath,
                Paths.get("/etc", Constants.CONFIG_DIR),
                Paths.get("/usr/local/etc", Constants.CONFIG_DIR)
            };
        }
    }
    public Path resolveCredentialsFile(String tunnelId) {
        String fileName = tunnelId + ".json";
        String userHome = getUserHome();
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        for (Path dir : getCloudflaredPaths(userHome, os)) {
            Path candidate = dir.resolve(fileName);
            try {
                if (Files.isRegularFile(candidate)) {
                    return candidate;
                }
            } catch (Exception e) {
                Constants.LOG.debug("Failed checking credentials file at {}", candidate, e);
            }
        }
        Path existingDir = getCloudflaredDirectory();
        if (existingDir != null) {
            return existingDir.resolve(fileName);
        }
        return Paths.get(userHome, Constants.CLOUDFLARED_DIR_NAME, fileName);
    }

    public boolean isAuthenticated() {
        Path cloudflaredDir = getCloudflaredDirectory();
        if (cloudflaredDir != null) {
            Path certFile = cloudflaredDir.resolve(Constants.CLOUDFLARED_CERT_FILE);
            if (Files.exists(certFile)) {
                Constants.LOG.debug("Cloudflared is authenticated.");
                return true;
            } else {
                Constants.LOG.debug("Cloudflared cert.pem not found, not authenticated.");
            }
        } else {
            Constants.LOG.debug("Cloudflared directory not found, not authenticated.");
        }
        return false;
    }
	private static final Pattern LOGIN_URL_REGEX = Pattern.compile("(https://dash\\.cloudflare\\.com/\\S+|https?://\\S+)", Pattern.CASE_INSENSITIVE);

	public CompletableFuture<Boolean> authenticate() {
		return authenticate(null, null);
	}

	public CompletableFuture<Boolean> authenticate(java.util.function.Consumer<String> urlCallback) {
		return authenticate(urlCallback, null);
	}

	public CompletableFuture<Boolean> authenticate(
			java.util.function.Consumer<String> urlCallback,
			java.util.function.BooleanSupplier isStillAllowed
	) {
		CompletableFuture<Boolean> result = new CompletableFuture<>();
		AtomicBoolean urlCaptured = new AtomicBoolean(false);
		java.util.function.Consumer<String> lineHandler = line -> {
			if (line == null) {
				return;
			}
			Matcher loginMatcher = LOGIN_URL_REGEX.matcher(line.trim());
			String matchedUrl = null;
			if (loginMatcher.find()) {
				matchedUrl = loginMatcher.group(1);
			} else {
				Matcher fallbackMatcher = URL_REGEX.matcher(line.trim());
				if (fallbackMatcher.matches()) {
					matchedUrl = fallbackMatcher.group();
				}
			}
			if (matchedUrl != null && urlCaptured.compareAndSet(false, true)) {
				Constants.LOG.info("Please authenticate cloudflared by visiting the following URL in your browser:");
				Constants.LOG.info(matchedUrl);
				Constants.LOG.info("The program will open a browser window in the machine running this server.");
				Constants.LOG.info("If you are running this server on a headless machine, please copy and paste the URL into a browser on another device.");
				if (urlCallback != null) {
					urlCallback.accept(matchedUrl);
				}
			}
		};
		try {
			cancelAuthentication();
			Process process = processHandler.runAsyncIfAllowed(
					new SubCommand(Constants.CMD_TUNNEL, Constants.CMD_LOGIN),
					null,
					null,
					lineHandler,
					err -> {
						Constants.LOG.debug(err);
						lineHandler.accept(err);
					},
					isStillAllowed
			);
			if (process == null) {
				result.complete(false);
				return result;
			}
			Process previousProcess = activeAuthProcess.getAndSet(process);
			if (previousProcess != null && previousProcess != process && previousProcess.isAlive()) {
				previousProcess.destroyForcibly();
			}
			CompletableFuture<Boolean> previousFuture = activeAuthFuture.getAndSet(result);
			if (previousFuture != null && previousFuture != result) {
				previousFuture.complete(false);
			}
			if (isStillAllowed != null && !isStillAllowed.getAsBoolean()) {
				cancelAuthentication();
				return result;
			}

			Thread authShutdownHook = new Thread(() -> {
				try {
					if (process.isAlive()) {
						process.destroy();
						try {
							process.waitFor();
						} catch (InterruptedException ie) {
							Thread.currentThread().interrupt();
							process.destroyForcibly();
						}
					}
				} catch (Exception e) {
					Constants.LOG.debug("Failed to stop cloudflared auth process during shutdown", e);
				}
			}, "serverflared-auth-shutdown-hook");

			Runtime.getRuntime().addShutdownHook(authShutdownHook);

			CompletableFuture.runAsync(() -> {
				try {
					int exit = process.waitFor();
					boolean allowed = (isStillAllowed == null || isStillAllowed.getAsBoolean());
					result.complete(exit == 0 && allowed);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					if (process.isAlive()) {
						process.destroyForcibly();
					}
					result.complete(false);
				} finally {
					activeAuthProcess.compareAndSet(process, null);
					activeAuthFuture.compareAndSet(result, null);
					try {
						Runtime.getRuntime().removeShutdownHook(authShutdownHook);
					} catch (IllegalStateException ignored) {
					}
				}
			});
		} catch (IOException e) {
			Constants.LOG.error("Failed to start authentication", e);
			result.complete(false);
		}
		return result;
	}


    public enum TunnelLookupStatus {
        EXISTS,
        NOT_FOUND,
        ERROR
    }

    public boolean validateTunnelExist(TunnelInfo info) {
        return lookupTunnelStatus(info) == TunnelLookupStatus.EXISTS;
    }

    public boolean validateTunnelExist(String tunnelIdOrName) {
        return lookupTunnelStatus(tunnelIdOrName) == TunnelLookupStatus.EXISTS;
    }

    public TunnelLookupStatus lookupTunnelStatus(TunnelInfo info) {
        if (info == null) {
            return TunnelLookupStatus.ERROR;
        }
        String name = info.getName();
        String id = info.getId();
        boolean hasName = name != null && !name.trim().isEmpty();
        boolean hasId = !isDefaultTunnelUUID(id);

        if (!hasName && !hasId) {
            return TunnelLookupStatus.ERROR;
        }

        if (hasName) {
            TunnelLookupStatus byName = lookupTunnelStatus(name.trim());
            if (byName == TunnelLookupStatus.EXISTS || byName == TunnelLookupStatus.ERROR) {
                return byName;
            }
        }

        if (hasId) {
            return lookupTunnelStatus(id.trim());
        }

        return TunnelLookupStatus.NOT_FOUND;
    }

    public TunnelLookupStatus lookupTunnelStatus(String tunnelIdOrName) {
        if (tunnelIdOrName == null || tunnelIdOrName.trim().isEmpty()) {
            return TunnelLookupStatus.ERROR;
        }
        final AtomicBoolean notFound = new AtomicBoolean(false);
        final AtomicBoolean sawOutput = new AtomicBoolean(false);
        Constants.LOG.debug("Checking cloudflared tunnel info for '{}'", tunnelIdOrName);
        java.util.function.Consumer<String> lineConsumer = output -> {
            if (output == null || output.trim().isEmpty()) {
                return;
            }
            sawOutput.set(true);
            if (isTunnelNotFound(output)) {
                tunnelNotFound(tunnelIdOrName);
                notFound.set(true);
            }
        };
        Process process = processHandler.run(
            new SubCommand(Constants.CMD_TUNNEL, Constants.CMD_INFO, tunnelIdOrName),
            lineConsumer,
            lineConsumer
        );
        if (process == null) {
            return TunnelLookupStatus.ERROR;
        }
        int exitCode = process.exitValue();
        if (exitCode == 0 && !notFound.get() && sawOutput.get()) {
            return TunnelLookupStatus.EXISTS;
        }
        if (notFound.get()) {
            return TunnelLookupStatus.NOT_FOUND;
        }
        Constants.LOG.warn("cloudflared tunnel info '{}' failed with exit code {} without confirming tunnel absence.",
            tunnelIdOrName, exitCode);
        return TunnelLookupStatus.ERROR;
    }
    /*
    public DetailedTunnelInfo getDetailedTunnelInfo(TunnelInfo tunnel) {
        if(isDefaultTunnelUUID(tunnel.getId())) return null;
        // try with name first then id
        TunnelInfo info = getTunnelInfo(tunnel.getName());
        if(info == null) {
            if(tunnel.getId().equals(new UUID(0,0).toString())) return null;
            info = getTunnelInfo(tunnel.getId());
            if (info == null) {
                tunnelNotFound(tunnel.getId());
                return null;
            }
        }
        return info;
    }
    public DetailedTunnelInfo getDetailedTunnelInfo(String tunnelIdOrName) {
        TunnelInfo info = new TunnelInfo();
        try {
            Process process = processHandler.executeCommandAsync(new SubCommand(Constants.CMD_TUNNEL, Constants.CMD_INFO, tunnelIdOrName));
            processHandler.captureProcessOutput(process, line -> {
                Matcher matcher = TUNNEL_INFO_REGEX.matcher(line.trim());
                Constants.LOG.info(line);

                if (isTunnelNotFound(line)) {
                   tunnelNotFound(tunnelIdOrName);;
                    return null;
                }
                if (matcher.find()) {
                    if (matcher.group(1) != null) {
                        info.setName(matcher.group(1));
                    } else if (matcher.group(2) != null) {
                        info.setId(matcher.group(2));
                        // TODO: Handle created date if needed
                        // TODO: handle connector data
                    } else if (matcher.group(3) != null) {
                        try {
                            info.setCreated(Date.from(Instant.parse(matcher.group(3))));
                            Constants.LOG.info(matcher.group(3));
                        } catch (DateTimeParseException e) {
                            info.setCreated(null);
                            System.err.println("Invalid date format: " + matcher.group(3));
                        }
                     }
                }
                return Optional.empty();
            });
        } catch (IOException e) {
            Constants.LOG.error("error", e);
        }
        return info;
    }
    */
    public TunnelInfo getTunnelInfo(TunnelInfo tunnel) {
        if (tunnel == null) {
            Constants.LOG.debug("getTunnelInfo called with null tunnel");
            return null;
        }
        Constants.LOG.debug("getTunnelInfo called for id={} name={}", tunnel.getId(), tunnel.getName());
        // try with name first then id
        TunnelInfo info = getTunnelInfo(tunnel.getName());
        if (info == null) {
            Constants.LOG.debug("No tunnel found by name='{}', trying id='{}'", tunnel.getName(), tunnel.getId());
            if (isDefaultTunnelUUID(tunnel.getId())) {
                Constants.LOG.debug("Tunnel id equals zero UUID, returning null");
                return null;
            }
            info = getTunnelInfo(tunnel.getId());
            if (info == null) {
                tunnelNotFound(tunnel.getId());
                Constants.LOG.debug("No tunnel found by id='{}', returning null", tunnel.getId());
                return null;
            }
        } else {
            Constants.LOG.debug("Tunnel found by name='{}'", tunnel.getName());
        }
        Constants.LOG.debug("Returning tunnel info: {}", info);
        return info;
    }
    public TunnelInfo getTunnelInfo(String tunnelIdOrName) {
        if (tunnelIdOrName == null || tunnelIdOrName.trim().isEmpty()) {
            return null;
        }
        final String query = tunnelIdOrName.trim();
        final String filterFlag = EXACT_UUID_REGEX.matcher(query).matches() ? "--id" : "--name";
        AtomicReference<TunnelInfo> info = new AtomicReference<>(null);
        Process process = processHandler.run(
            new SubCommand(Constants.CMD_TUNNEL, Constants.CMD_LIST, filterFlag, query),
            line -> {
                Matcher matcher = TUNNEL_INFO_REGEX.matcher(line.trim());
                if (isTunnelNotFound(line)) {
                    tunnelNotFound(query);
                    info.set(null);
                }
                if (matcher.find()) {
                    if (matcher.group(1).equals(query) || matcher.group(2).equals(query)) {
                        TunnelInfo tunnelInfo = new TunnelInfo();
                        tunnelInfo.setId(matcher.group(1));
                        tunnelInfo.setName(matcher.group(2));
                        info.set(tunnelInfo);
                    }
                }
            },
            Constants.LOG::error
        );
        if (process == null || process.exitValue() != 0) {
            return null;
        }
        return info.get();
    }
    private static boolean isTunnelNotFound(String line) {
        String lowerLine = line.toLowerCase();
        return lowerLine.contains("is neither the id nor the name of any of your tunnels") ||
               lowerLine.contains("but found 0 tunnels");
    }
    public String getBinaryPath() {
        return binaryPath;
    }
    public boolean isDefaultTunnelUUID(String tunnelUUID) {
        return tunnelUUID == null || tunnelUUID.trim().isEmpty() || tunnelUUID.equals(new UUID(0, 0).toString());
    }
    public void tunnelNotFound(String tunnelIdOrName) {
        Constants.LOG.debug("Tunnel with ID or Name '{}' not found", tunnelIdOrName);
    }
	public void cancelAuthentication() {
		Process proc = activeAuthProcess.getAndSet(null);
		CompletableFuture<Boolean> future = activeAuthFuture.getAndSet(null);
		if (proc != null) {
			try {
				if (proc.isAlive()) {
					proc.destroy();
					if (!proc.waitFor(2, java.util.concurrent.TimeUnit.SECONDS)) {
						proc.destroyForcibly();
						proc.waitFor(2, java.util.concurrent.TimeUnit.SECONDS);
					}
				}
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				proc.destroyForcibly();
			} catch (Exception e) {
				Constants.LOG.debug("Failed to cancel cloudflared auth process", e);
			}
		}
		if (future != null) {
			future.complete(false);
		}
	}

	public void terminateProcesses() {
		cancelAuthentication();
		processHandler.terminate();
	}
}

