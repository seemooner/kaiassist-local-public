package io.github.seemooner.kaiassistlocal;

/** Accessed on the main looper. Retains an opaque token, never a Service. */
final class ServiceOwner {
    private Object owner;
    void bind(Object token) { owner = token; }
    boolean owns(Object token) { return owner != null && owner == token; }
    boolean release(Object token) {
        if (!owns(token)) return false;
        owner = null;
        return true;
    }
}
