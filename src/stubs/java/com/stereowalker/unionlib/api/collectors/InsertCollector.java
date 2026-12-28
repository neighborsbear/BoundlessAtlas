package com.stereowalker.unionlib.api.collectors;
import com.stereowalker.unionlib.insert.InsertHandler;
public interface InsertCollector {
    <X extends InsertHandler.Insert, T extends InsertHandler.InsertWrapper<X>> void addInsert(InsertHandler<X> handler, InsertHandler.InsertWrapper<X> insert);
}
