package dev.bentianjia.globalreplay;

import dev.bentianjia.globalreplay.cleanup.AutoDeleteService;
import dev.bentianjia.globalreplay.command.ReplayCommand;
import dev.bentianjia.globalreplay.config.ReplayConfig;
import dev.bentianjia.globalreplay.exclusion.ExclusionService;
import dev.bentianjia.globalreplay.recording.RecordingService;
import dev.bentianjia.globalreplay.replay.ReadOnlyReplayListener;
import dev.bentianjia.globalreplay.replay.ReplaySessionManager;
import dev.bentianjia.globalreplay.storage.ReplayStorage;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class GlobalReplayPlugin extends JavaPlugin {
    private ReplayConfig replayConfig;
    private ReplayStorage replayStorage;
    private ExclusionService exclusionService;
    private RecordingService recordingService;
    private ReplaySessionManager replaySessionManager;
    private AutoDeleteService autoDeleteService;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadInternalConfig();

        replayStorage = new ReplayStorage(this);
        exclusionService = new ExclusionService(this, replayConfig);
        recordingService = new RecordingService(this, replayStorage, exclusionService);
        replaySessionManager = new ReplaySessionManager(this, replayStorage, replayConfig);
        autoDeleteService = new AutoDeleteService(this, replayStorage, replayConfig);

        replayStorage.start(replayConfig);
        autoDeleteService.start();
        recordingService.start();

        getServer().getPluginManager().registerEvents(recordingService, this);
        getServer().getPluginManager().registerEvents(new ReadOnlyReplayListener(replaySessionManager), this);

        ReplayCommand replayCommand = new ReplayCommand(
                replaySessionManager,
                replayStorage,
                () -> replayConfig,
                this::reloadGlobalReplay
        );
        PluginCommand command = getCommand("replay");
        if (command != null) {
            command.setExecutor(replayCommand);
            command.setTabCompleter(replayCommand);
        }

        getLogger().info("GlobalReplay enabled by bentianjia.");
    }

    @Override
    public void onDisable() {
        if (replaySessionManager != null) {
            replaySessionManager.shutdown();
        }
        if (recordingService != null) {
            recordingService.stop();
        }
        if (autoDeleteService != null) {
            autoDeleteService.stop();
        }
        if (replayStorage != null) {
            replayStorage.stop();
        }
        getLogger().info("GlobalReplay disabled.");
    }

    public void reloadGlobalReplay() {
        reloadConfig();
        reloadInternalConfig();

        if (exclusionService != null) {
            exclusionService.reload(replayConfig);
        }
        if (replayStorage != null) {
            replayStorage.start(replayConfig);
        }
        if (replaySessionManager != null) {
            replaySessionManager.reload(replayConfig);
        }
        if (autoDeleteService != null) {
            autoDeleteService.reload(replayConfig);
        }
    }

    private void reloadInternalConfig() {
        replayConfig = ReplayConfig.load(this);
    }
}
