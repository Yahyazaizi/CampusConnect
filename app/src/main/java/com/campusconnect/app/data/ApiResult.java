package com.campusconnect.app.data;

import java.util.Objects;

/** Résultat d'un appel REST : succès avec valeur, ou échec avec une {@link ApiError}. */
public sealed interface ApiResult<T> permits ApiResult.Success, ApiResult.Failure {

    final class Success<T> implements ApiResult<T> {
        private final T value;

        public Success(T value) { this.value = value; }

        public T getValue() { return value; }

        @Override public boolean equals(Object o) {
            return this == o || (o instanceof Success && Objects.equals(value, ((Success<?>) o).value));
        }

        @Override public int hashCode() { return Objects.hash(value); }

        @Override public String toString() { return "Success(value=" + value + ")"; }
    }

    final class Failure<T> implements ApiResult<T> {
        private final ApiError error;

        public Failure(ApiError error) { this.error = error; }

        public ApiError getError() { return error; }

        @Override public boolean equals(Object o) {
            return this == o || (o instanceof Failure && Objects.equals(error, ((Failure<?>) o).error));
        }

        @Override public int hashCode() { return Objects.hash(error); }

        @Override public String toString() { return "Failure(error=" + error + ")"; }
    }
}
