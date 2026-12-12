package forge.webtable;

import java.util.Map;
import java.util.Set;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.webtable.state.GameStateSerializer;

public class GameStateSerializerTest {

    @Test
    public void nullGameProducesNotReadySnapshot() {
        final Map<String, Object> state = GameStateSerializer.serialize(null, null, Set.of(), Set.of(), Set.of());
        Assert.assertEquals(state.get("ready"), Boolean.FALSE);
        Assert.assertFalse(state.containsKey("players"));
    }
}
