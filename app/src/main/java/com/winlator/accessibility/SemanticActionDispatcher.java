package com.winlator.accessibility;

import android.os.Bundle;

public interface SemanticActionDispatcher {
    boolean dispatch(SemanticNode node, int action, Bundle arguments);
}
