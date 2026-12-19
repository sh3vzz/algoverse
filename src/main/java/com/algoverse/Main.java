package com.algoverse;

import com.algoverse.puzzle.PuzzleEngine;
import com.algoverse.puzzle.PuzzleRegistry;
import com.algoverse.service.AuthService;
import com.algoverse.service.FriendService;
import com.algoverse.service.GameService;
import com.algoverse.service.ProfileService;
import com.algoverse.service.RoomService;
import com.algoverse.store.GameStore;
import com.algoverse.web.ApiServer;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;

/**
 * Main entrypoint for AlgoVerse — 3D Algorithmic Puzzles Web Application.
 * Launches the pure-Java HTTP + SSE server bound on 0.0.0.0 for desktop &amp; mobile LAN play.
 */
public class Main {
    public static void main(String[] args) throws Exception {
        int port = 8080;
        String envPort = System.getenv("PORT");
        if (args.length > 0) {
            port = Integer.parseInt(args[0].trim());
        } else if (envPort != null && !envPort.isBlank()) {
            port = Integer.parseInt(envPort.trim());
        }

        GameStore store = new GameStore();
        PuzzleRegistry registry = new PuzzleRegistry();
        PuzzleEngine engine = new PuzzleEngine();
        ProfileService profileService = new ProfileService(store, registry);
        AuthService authService = new AuthService(store, profileService);
        FriendService friendService = new FriendService(store, profileService);
        GameService gameService = new GameService(store, registry, engine, profileService);
        RoomService roomService = new RoomService(store, registry, engine, profileService, gameService);

        ApiServer server = null;
        java.net.BindException lastBind = null;
        for (int candidatePort = port; candidatePort <= port + 20; candidatePort++) {
            try {
                server = new ApiServer(candidatePort, authService, profileService, friendService, gameService, roomService);
                break;
            } catch (java.net.BindException be) {
                lastBind = be;
                System.out.println("[AlgoVerse] Port " + candidatePort + " is already in use; trying port " + (candidatePort + 1) + "...");
            }
        }
        if (server == null) {
            throw lastBind != null ? lastBind : new java.net.BindException("No free port available near " + port);
        }
        final ApiServer activeServer = server;
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\n[AlgoVerse] Saving state and shutting down...");
            activeServer.stop();
            store.save();
            store.flushCloudSync();
        }));
        activeServer.start();

        printStartupBanner(activeServer.getPort(), store);
        Thread.currentThread().join();
    }

    private static void printStartupBanner(int port, GameStore store) {
        System.out.println("==================================================================");
        System.out.println("  ALGOVERSE :: 3D Algorithmic Puzzles & DSA Multiplayer Server");
        System.out.println("  Book Reference: Levitin & Levitin, Puzzles #1-#30 (pp. 32-39)");
        System.out.println("==================================================================");
        System.out.println("  Local Browser : http://localhost:" + port);
        System.out.println("  Cloud Sync    : " + (store.isCloudSyncEnabled()
                ? store.getCloudSyncProvider() + " (enabled)"
                : "LOCAL_ONLY (data/store.json)"));
        try {
            Enumeration<NetworkInterface> nics = NetworkInterface.getNetworkInterfaces();
            while (nics.hasMoreElements()) {
                NetworkInterface nic = nics.nextElement();
                if (!nic.isUp() || nic.isLoopback() || nic.isVirtual()) continue;
                Enumeration<InetAddress> addrs = nic.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        System.out.println("  Mobile / LAN  : http://" + addr.getHostAddress() + ":" + port
                                + "  (" + nic.getDisplayName() + ")");
                    }
                }
            }
        } catch (Exception ignored) {
        }
        System.out.println("------------------------------------------------------------------");
        System.out.println("  Tip: On Windows, allow Java in Windows Firewall if connecting");
        System.out.println("       from a mobile phone or second device on the same Wi-Fi.");
        System.out.println("==================================================================");
    }
}
