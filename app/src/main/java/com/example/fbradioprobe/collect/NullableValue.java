package com.example.fbradioprobe.collect;

import com.example.fbradioprobe.data.enums.NullReason;

import java.util.Objects;
import java.util.function.Function;

/** Either a measured value or NULL with exactly one reason (constitution principle II). */
public final class NullableValue<T> {

    private final T value;
    private final NullReason reason;

    private NullableValue(T value, NullReason reason) {
        this.value = value;
        this.reason = reason;
    }

    public static <T> NullableValue<T> of(T value) {
        return new NullableValue<>(Objects.requireNonNull(value, "use absent(reason) for NULL"), null);
    }

    public static <T> NullableValue<T> absent(NullReason reason) {
        return new NullableValue<>(null, Objects.requireNonNull(reason, "a NULL needs a reason"));
    }

    public boolean isPresent() {
        return value != null;
    }

    /** The value, or null when absent. */
    public T value() {
        return value;
    }

    /** The reason, or null when present. */
    public NullReason reason() {
        return reason;
    }

    /** Maps a present value; an absent value keeps its reason. */
    public <R> NullableValue<R> map(Function<T, R> f) {
        return isPresent() ? of(f.apply(value)) : absent(reason);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof NullableValue)) {
            return false;
        }
        NullableValue<?> other = (NullableValue<?>) o;
        return Objects.equals(value, other.value) && reason == other.reason;
    }

    @Override
    public int hashCode() {
        return Objects.hash(value, reason);
    }

    @Override
    public String toString() {
        return isPresent() ? String.valueOf(value) : "NULL(" + reason + ")";
    }
}
