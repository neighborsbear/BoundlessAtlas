package com.stereowalker.unionlib.insert.handler;
import com.stereowalker.unionlib.insert.InsertHandler;
public class EmptyHandler extends InsertHandler<EmptyHandler.Insert> {
    public record Insert() implements InsertHandler.Insert {}
}
