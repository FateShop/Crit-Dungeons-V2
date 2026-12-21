package com.github.noamm9.untitled.etherwarp.core;

public final class EtherwarpChainPolicy {
    public static final int MAX_PENDING=16;
    public static final long PREPARATION_MS=50;
    public static boolean stableSupport(Geometry.Block target,EtherwarpWorldSnapshot world) {
        double top=world.get(target).collision().stream().filter(b->b.x0()<=.5&&b.x1()>=.5&&b.z0()<=.5&&b.z1()>=.5)
            .mapToDouble(Geometry.Box::y1).max().orElse(Double.NaN);
        return Double.isFinite(top)&&top>0&&Math.abs(top-Math.ceil(top))<1e-6;
    }
    public static boolean automaticBatch(int remaining,boolean enabled,boolean noRotate,boolean upstreamPending) {
        return remaining>1&&enabled&&!noRotate&&!upstreamPending;
    }
}
