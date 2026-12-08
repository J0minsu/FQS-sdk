package com.f4.fqs.springSdk.sdk;

import com.f4.fqs.springSdk.response.QueueRank;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * FQSSdk provides a set of functionalities to interact with a queue system.
 * This interface allows users to add items to the queue, consume items from the queue,
 * and retrieve the rank of specific items within the queue.
 *
 * Implementations of this interface should handle the underlying logic for
 * communicating with the queue service, including error handling and response processing.
 */
public interface FQSSdk {

    /**
     * Adds an item to the queue.
     *
     * @return The identifier of the added item.
     */
    String enqueue();

    /**
     * Consumes items from the queue.
     *
     * @param size The number of items to consume (1 to 1,000). If null, the server default (1) is used.
     * @return A list of consumed items, oldest first.
     */
    List<String> dequeue(Integer size);

    /**
     * Retrieves the current status of a specific item in the queue.
     *
     * @param identifier The identifier returned by {@link #enqueue()}.
     * @return {@code WAITING} with the number of people ahead (0 = next in line), or {@code ADMITTED}.
     *         {@code pollAfterSeconds} tells how long to wait before asking again.
     * @throws com.f4.fqs.springSdk.exception.FQSException with error code QUEUE_001 if the item is not in the queue.
     */
    QueueRank retrieveQueueRank(UUID identifier);

    /**
     * Polls {@link #retrieveQueueRank(UUID)} until the item is admitted, waiting {@code pollAfterSeconds}
     * between calls as the server suggests. This blocks the calling thread, so use it from a worker thread,
     * not from a request-handling thread of a busy server.
     *
     * @param identifier The identifier returned by {@link #enqueue()}.
     * @param timeout    How long to wait in total.
     * @return The final {@code ADMITTED} status.
     * @throws com.f4.fqs.springSdk.exception.FQSTimeoutException if not admitted within the timeout (still in line).
     */
    default QueueRank awaitAdmission(UUID identifier, Duration timeout) {
        return awaitAdmission(identifier, timeout, null);
    }

    /**
     * Same as {@link #awaitAdmission(UUID, Duration)}, calling {@code onUpdate} with every status received
     * (for example to show the current rank to the user).
     */
    QueueRank awaitAdmission(UUID identifier, Duration timeout, Consumer<QueueRank> onUpdate);
}
