package forge.net;

import forge.gamemodes.net.DeltaSyncDiagnostics;
import forge.gamemodes.net.DeltaSyncDiagnostics.SyncMsgType;
import forge.localinstance.properties.ForgeConstants;
import forge.localinstance.properties.ForgeProfileProperties;
import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Ring-buffer + dump-file coverage for {@link DeltaSyncDiagnostics}.
 * Uses an isolated temp directory — never the real adventure save dir.
 */
public class DeltaSyncDiagnosticsTest {

    @BeforeClass
    public void bindTestUserDir() {
        final String prop = System.getProperty(ForgeProfileProperties.TEST_USER_DIR_PROPERTY);
        Assert.assertNotNull(prop, "Surefire must set forge.test.userDir");
        Path user = Path.of(ForgeConstants.USER_DIR).toAbsolutePath().normalize();
        Path expected = Path.of(prop).toAbsolutePath().normalize();
        Assert.assertTrue(user.startsWith(expected),
                "USER_DIR must stay under the test user home, was " + user);
        Assert.assertFalse(Path.of(ForgeConstants.NETWORK_LOGS_DIR).startsWith(Path.of(ForgeConstants.USER_ADVENTURE_DIR)),
                "NETWORK_LOGS_DIR must not be under USER_ADVENTURE_DIR");
    }

    @Test
    public void ringBufferKeepsLastFiftyAndDumpWritesOutsideAdventureDir() throws Exception {
        Path temp = Files.createTempDirectory("deltasync-diag-test");
        DeltaSyncDiagnostics diag = new DeltaSyncDiagnostics("guest-test");
        diag.setLogDirOverride(temp);

        for (int i = 0; i < 60; i++) {
            diag.recordDelta(i, i % 2 == 0 ? i : null, null, "n=" + i);
        }
        List<DeltaSyncDiagnostics.SyncMessage> ring = diag.snapshotRing();
        Assert.assertEquals(ring.size(), DeltaSyncDiagnostics.RING_CAPACITY);
        Assert.assertEquals(ring.get(0).seq, 10L, "oldest kept message should be seq 10 after 60 inserts");
        Assert.assertEquals(ring.get(ring.size() - 1).seq, 59L);

        diag.recordChecksumMismatch(22L, 111, 222, null);
        Path dump = diag.dump("checksum-mismatch", 111, 222, "seq=22");
        Assert.assertNotNull(dump);
        Assert.assertTrue(Files.isRegularFile(dump));
        Assert.assertTrue(dump.startsWith(temp), "dump must land in the override/temp dir");
        Assert.assertFalse(dump.toString().contains(ForgeConstants.USER_ADVENTURE_DIR),
                "must never write under USER_ADVENTURE_DIR");

        String body = Files.readString(dump);
        Assert.assertTrue(body.contains("serverChecksum=111"));
        Assert.assertTrue(body.contains("clientChecksum=222"));
        Assert.assertTrue(body.contains("CHECKSUM_MISMATCH"));
        Assert.assertTrue(body.contains("APPLY_DELTA"));
    }

    @Test
    public void resyncBackoffAndCapPreventLoops() throws Exception {
        DeltaSyncDiagnostics hardCap = new DeltaSyncDiagnostics("guest-cap");
        Path temp = Files.createTempDirectory("deltasync-cap-test");
        hardCap.setLogDirOverride(temp);

        int accepted = 0;
        long start = System.currentTimeMillis();
        while (System.currentTimeMillis() - start < 120_000
                && accepted < DeltaSyncDiagnostics.MAX_RESYNC_ATTEMPTS + 3) {
            if (hardCap.tryBeginResyncRequest("loop")) {
                accepted++;
                // Leave in-flight set; wait out the growing backoff window.
                Thread.sleep(DeltaSyncDiagnostics.RESYNC_BACKOFF_CAP_MS + 100L);
            } else if (hardCap.getResyncAttempts() >= DeltaSyncDiagnostics.MAX_RESYNC_ATTEMPTS) {
                break;
            } else {
                Thread.sleep(100L);
            }
        }
        Assert.assertEquals(accepted, DeltaSyncDiagnostics.MAX_RESYNC_ATTEMPTS);
        Assert.assertFalse(hardCap.tryBeginResyncRequest("over-cap"));
        Assert.assertTrue(hardCap.snapshotRing().stream().anyMatch(m -> m.type == SyncMsgType.RESYNC_REQUEST));

        hardCap.noteResyncRecovered();
        Assert.assertEquals(hardCap.getResyncAttempts(), 0);
        Assert.assertTrue(hardCap.tryBeginResyncRequest("after-recover"));
    }
}
