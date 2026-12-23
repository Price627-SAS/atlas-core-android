package com.atlascore.android;

interface IAtlasShellService {
    String execAllowlisted(String command);
    void destroy();
}
