package com.f4.fqs.sdk.spring;

import com.f4.fqs.sdk.FQSSdk;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 설정에 적은 큐들을 이름으로 꺼내는 빈이에요. {@code f4.fqs.queues.<이름>} 이 이름이 되고,
 * 단축 설정({@code f4.fqs.queue-id})은 {@value #DEFAULT} 라는 이름으로 들어 있어요.
 *
 * <pre>{@code
 * @Service
 * class TicketService {
 *     private final FQSSdk concert;
 *     TicketService(FQSQueues queues) { this.concert = queues.get("concert"); }
 * }
 * }</pre>
 */
public final class FQSQueues {

    public static final String DEFAULT = "default";

    private final Map<String, FQSSdk> byName;

    public FQSQueues(Map<String, FQSSdk> byName) {
        this.byName = Collections.unmodifiableMap(new LinkedHashMap<>(byName));
    }

    /** @throws IllegalArgumentException 설정에 없는 이름이면 (오타를 바로 알 수 있게 설정된 이름을 같이 알려 줘요). */
    public FQSSdk get(String name) {
        FQSSdk sdk = byName.get(name);
        if (sdk == null) {
            throw new IllegalArgumentException("No FQS queue named '" + name + "'. Configured: " + byName.keySet()
                    + " (set f4.fqs.queues." + name + ".queue-id and secret-key)");
        }
        return sdk;
    }

    public Set<String> names() {
        return byName.keySet();
    }

    public Map<String, FQSSdk> asMap() {
        return byName;
    }
}
