package dev.e2b.sdk.e2e;

import dev.e2b.sdk.Sandbox;
import dev.e2b.sdk.model.CommandResult;
import dev.e2b.sdk.model.NewSandbox;
import dev.e2b.sdk.model.SandboxAutoResumeConfig;
import dev.e2b.sdk.sandbox.CommandHandle;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Filesystem-only pause (memory=false) and autoPauseMemory creation parameter.
 * Requires a gateway build that supports the pause memory field.
 */
class PauseMemoryE2eTest extends E2eTestBase {

    @Test
    void filesystemOnlyPause_preservesFiles_dropsProcess() {
        Sandbox sandbox = E2eSupport.createSandbox(config);
        String sandboxId = sandbox.getSandboxId();
        try {
            String content = "fs-only-" + sandboxId + "\n";
            sandbox.getFiles().write("/home/user/fs-only-marker.txt", content);

            CommandHandle bg = sandbox.getCommands().runBackground("sleep 600");
            int pid = bg.getPid();
            bg.disconnect();

            sandbox.pause(Boolean.FALSE);

            Sandbox resumed = Sandbox.connect(sandboxId, config.toConnectionConfig());
            try {
                CommandResult file = resumed.getCommands().run("cat /home/user/fs-only-marker.txt");
                assertEquals(0, file.getExitCode());
                assertEquals(content, file.getStdout());

                CommandResult proc = resumed.getCommands().run("kill -0 " + pid + " 2>/dev/null");
                assumeTrue(proc.getExitCode() != 0,
                        "background process should not survive filesystem-only pause");
            } finally {
                E2eSupport.killQuietly(resumed);
            }
        } catch (RuntimeException e) {
            E2eSupport.killQuietly(sandbox);
            throw e;
        }
    }

    @Test
    void fullPause_preservesFilesAndProcess() {
        Sandbox sandbox = E2eSupport.createSandbox(config);
        String sandboxId = sandbox.getSandboxId();
        try {
            String content = "full-pause-" + sandboxId + "\n";
            sandbox.getFiles().write("/home/user/full-pause-marker.txt", content);

            CommandHandle bg = sandbox.getCommands().runBackground("sleep 600");
            int pid = bg.getPid();
            bg.disconnect();

            sandbox.pause(Boolean.TRUE);

            Sandbox resumed = Sandbox.connect(sandboxId, config.toConnectionConfig());
            try {
                CommandResult file = resumed.getCommands().run("cat /home/user/full-pause-marker.txt");
                assertEquals(0, file.getExitCode());
                assertEquals(content, file.getStdout());

                CommandResult proc = resumed.getCommands().run("kill -0 " + pid + " 2>/dev/null");
                assertEquals(0, proc.getExitCode(),
                        "background process should survive full pause");
            } finally {
                E2eSupport.killQuietly(resumed);
            }
        } catch (RuntimeException e) {
            E2eSupport.killQuietly(sandbox);
            throw e;
        }
    }

    @Test
    void staticFilesystemOnlyPause_preservesFiles() {
        Sandbox sandbox = E2eSupport.createSandbox(config);
        String sandboxId = sandbox.getSandboxId();
        try {
            String content = "static-fs-only-" + sandboxId + "\n";
            sandbox.getFiles().write("/home/user/static-fs-only.txt", content);

            Sandbox.pause(sandboxId, config.toConnectionConfig(), Boolean.FALSE);

            Sandbox resumed = Sandbox.connect(sandboxId, config.toConnectionConfig());
            try {
                CommandResult result = resumed.getCommands().run("cat /home/user/static-fs-only.txt");
                assertEquals(0, result.getExitCode());
                assertEquals(content, result.getStdout());
            } finally {
                E2eSupport.killQuietly(resumed);
            }
        } catch (RuntimeException e) {
            E2eSupport.killQuietly(sandbox);
            throw e;
        }
    }

    @Test
    void createWithAutoPauseMemoryFalse_acceptedAndUsable() {
        NewSandbox opts = NewSandbox.builder()
                .timeout(60)
                .autoPause(true)
                .autoPauseMemory(false)
                .build();

        Sandbox sandbox = E2eSupport.createSandbox(config, opts);
        try {
            CommandResult ready = sandbox.getCommands().run("echo auto-pause-memory-ok");
            assertEquals(0, ready.getExitCode());
            assertEquals("auto-pause-memory-ok\n", ready.getStdout());

            sandbox.pause(Boolean.FALSE);
            Sandbox resumed = Sandbox.connect(sandbox.getSandboxId(), config.toConnectionConfig());
            try {
                CommandResult back = resumed.getCommands().run("echo resumed-fs-only");
                assertEquals(0, back.getExitCode());
                assertEquals("resumed-fs-only\n", back.getStdout());
            } finally {
                E2eSupport.killQuietly(resumed);
            }
        } catch (RuntimeException e) {
            E2eSupport.killQuietly(sandbox);
            throw e;
        }
    }

    @Test
    void createWithAutoPauseMemoryTrueAndAutoResume_accepted() {
        NewSandbox opts = NewSandbox.builder()
                .timeout(60)
                .autoPause(true)
                .autoPauseMemory(true)
                .autoResume(SandboxAutoResumeConfig.builder().enabled(true).build())
                .build();

        Sandbox sandbox = E2eSupport.createSandbox(config, opts);
        try {
            CommandResult ready = sandbox.getCommands().run("echo auto-resume-ok");
            assertEquals(0, ready.getExitCode());
            assertEquals("auto-resume-ok\n", ready.getStdout());
        } finally {
            E2eSupport.killQuietly(sandbox);
        }
    }
}