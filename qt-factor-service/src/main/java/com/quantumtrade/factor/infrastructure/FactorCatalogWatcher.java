package com.quantumtrade.factor.infrastructure;

import com.quantumtrade.factor.domain.FactorMetadata;
import com.quantumtrade.factor.domain.FactorRegistry;
import com.quantumtrade.factor.expression.ExprNode;
import com.quantumtrade.factor.impl.ExpressionFactorComputer;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.nio.file.ClosedWatchServiceException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 监听 factor-catalog 目录变化，实现因子热加载。
 *
 * <p>仅当 {@code qt.factor.watch.enabled=true} 时激活。
 * 支持 CREATE / MODIFY / DELETE 事件，自动更新 FactorRegistry 和 FactorComputerRegistry。
 *
 * <p>限制：只监听 factors/ 根目录下的直接 YAML 文件，不递归子目录。
 */
@Component
public class FactorCatalogWatcher {

    private static final Logger log = LoggerFactory.getLogger(FactorCatalogWatcher.class);

    private final FactorRegistry factorRegistry;
    private final FactorComputerRegistry computerRegistry;
    private final Path catalogDir;
    private final boolean enabled;
    private final Map<String, String> fileNameToKey = new ConcurrentHashMap<>();
    private Thread watcherThread;

    public FactorCatalogWatcher(FactorRegistry factorRegistry,
                                 FactorComputerRegistry computerRegistry,
                                 @Value("${qt.factor.watch.enabled:false}") boolean enabled,
                                 @Value("${quantumtrade.factor-catalog.dir:}") String catalogDirStr) {
        this.factorRegistry = factorRegistry;
        this.computerRegistry = computerRegistry;
        this.catalogDir = FactorCatalogLoader.resolveDefaultCatalogDir(catalogDirStr);
        this.enabled = enabled;
    }

    @PostConstruct
    public void start() {
        if (!enabled) {
            log.info("factor catalog watcher disabled (qt.factor.watch.enabled=false)");
            return;
        }
        if (!Files.exists(catalogDir) || !Files.isDirectory(catalogDir)) {
            log.warn("factor catalog dir not found, watcher not started: {}", catalogDir.toAbsolutePath());
            return;
        }
        watcherThread = new Thread(this::run, "factor-catalog-watcher");
        watcherThread.setDaemon(true);
        watcherThread.start();
        log.info("factor catalog watcher started on: {}", catalogDir.toAbsolutePath());
    }

    @PreDestroy
    public void stop() {
        if (watcherThread != null) {
            watcherThread.interrupt();
        }
    }

    private void run() {
        try (WatchService watcher = FileSystems.getDefault().newWatchService()) {
            catalogDir.register(watcher,
                    StandardWatchEventKinds.ENTRY_CREATE,
                    StandardWatchEventKinds.ENTRY_MODIFY,
                    StandardWatchEventKinds.ENTRY_DELETE);

            while (!Thread.currentThread().isInterrupted()) {
                WatchKey key;
                try {
                    key = watcher.poll(5, TimeUnit.SECONDS);
                } catch (ClosedWatchServiceException e) {
                    break;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
                if (key == null) continue;

                for (WatchEvent<?> event : key.pollEvents()) {
                    Path fileName = (Path) event.context();
                    String name = fileName.toString();
                    if (!name.endsWith(".yaml") && !name.endsWith(".yml")) continue;
                    if (name.startsWith("_") || name.startsWith(".")) continue;

                    Path fullPath = catalogDir.resolve(fileName);
                    // macOS 可能会为同一操作触发多个事件，稍微等待一下
                    sleepQuietly(200);

                    WatchEvent.Kind<?> kind = event.kind();
                    try {
                        if (kind == StandardWatchEventKinds.ENTRY_CREATE) {
                            handleCreate(fullPath);
                        } else if (kind == StandardWatchEventKinds.ENTRY_MODIFY) {
                            handleModify(fullPath);
                        } else if (kind == StandardWatchEventKinds.ENTRY_DELETE) {
                            handleDelete(fullPath);
                        }
                    } catch (Exception e) {
                        log.error("failed to handle watcher event: {} {} err={}",
                                kind.name(), fullPath.getFileName(), e.toString());
                    }
                }
                key.reset();
            }
        } catch (IOException e) {
            log.error("factor catalog watcher failed", e);
        }
    }

    private void handleCreate(Path file) throws IOException {
        if (!Files.exists(file)) return;
        FactorCatalogLoader loader = new FactorCatalogLoader(catalogDir);
        FactorMetadata metadata = loader.parseSingle(file);
        String key = metadata.key();

        factorRegistry.registerOrReplace(metadata);
        fileNameToKey.put(file.getFileName().toString(), key);

        // 检查是否是表达因子
        String exprStr = (String) metadata.raw().get("expression");
        if (exprStr != null && !exprStr.isBlank()) {
            ExprNode expr = FactorCatalogLoader.parseExpression(exprStr, file);
            ExpressionFactorComputer computer = new ExpressionFactorComputer(metadata, expr);
            computerRegistry.registerOrReplace(computer);
            log.info("hot-loaded expression factor: {} from {}", key, file.getFileName());
        } else {
            log.info("hot-loaded factor metadata (requires restart for computer): {} from {}",
                    key, file.getFileName());
        }
    }

    private void handleModify(Path file) throws IOException {
        if (!Files.exists(file)) return;
        FactorCatalogLoader loader = new FactorCatalogLoader(catalogDir);
        FactorMetadata metadata = loader.parseSingle(file);
        String key = metadata.key();

        // 先清理旧的
        factorRegistry.unregister(key);
        computerRegistry.unregister(key);
        fileNameToKey.remove(file.getFileName().toString());

        // 重新注册
        factorRegistry.registerOrReplace(metadata);
        fileNameToKey.put(file.getFileName().toString(), key);

        String exprStr = (String) metadata.raw().get("expression");
        if (exprStr != null && !exprStr.isBlank()) {
            ExprNode expr = FactorCatalogLoader.parseExpression(exprStr, file);
            ExpressionFactorComputer computer = new ExpressionFactorComputer(metadata, expr);
            computerRegistry.registerOrReplace(computer);
            log.info("hot-reloaded expression factor: {} from {}", key, file.getFileName());
        }
    }

    private void handleDelete(Path file) {
        String fileName = file.getFileName().toString();
        String key = fileNameToKey.remove(fileName);
        if (key != null) {
            factorRegistry.unregister(key);
            computerRegistry.unregister(key);
            log.info("hot-unloaded factor: {} (file={})", key, fileName);
        } else {
            log.warn("could not find key for deleted file: {}", fileName);
        }
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
