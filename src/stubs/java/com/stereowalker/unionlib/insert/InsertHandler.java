package com.stereowalker.unionlib.insert;
public abstract class InsertHandler<X extends InsertHandler.Insert> {
    public interface Insert {}
    public interface InsertWrapper<T extends Insert> { void apply(T insert); }
}
