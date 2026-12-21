package com.github.noamm9.untitled.etherwarp.core;

/** Minecraft-independent geometry. Rotations are rounded to the floats Minecraft transmits. */
public final class Geometry {
    private Geometry() {}
    public record Vec(double x, double y, double z) {
        public Vec add(Vec b) { return new Vec(x+b.x, y+b.y, z+b.z); }
        public Vec sub(Vec b) { return new Vec(x-b.x, y-b.y, z-b.z); }
        public Vec scale(double s) { return new Vec(x*s,y*s,z*s); }
        public double length() { return Math.sqrt(x*x+y*y+z*z); }
        public double distance(Vec b) { return sub(b).length(); }
        public double axis(int a) { return a==0?x:a==1?y:z; }
    }
    public record Block(int x, int y, int z) {
        public Vec origin() { return new Vec(x,y,z); }
        public Block above(int n) { return new Block(x,y+n,z); }
        public static Block at(Vec v) { return new Block((int)Math.floor(v.x),(int)Math.floor(v.y),(int)Math.floor(v.z)); }
    }
    public record Box(double x0,double y0,double z0,double x1,double y1,double z1) {
        public static final Box FULL = new Box(0,0,0,1,1,1);
        public Box move(Vec v) { return new Box(x0+v.x,y0+v.y,z0+v.z,x1+v.x,y1+v.y,z1+v.z); }
        public double min(int a) { return a==0?x0:a==1?y0:z0; }
        public double max(int a) { return a==0?x1:a==1?y1:z1; }
        public boolean overlaps(Box b) {
            return x0<b.x1-1e-7 && x1>b.x0+1e-7 && y0<b.y1-1e-7 && y1>b.y0+1e-7 && z0<b.z1-1e-7 && z1>b.z0+1e-7;
        }
        /** First intersection along a unit ray, including an origin inside the shape. */
        public double hit(Vec eye, Vec dir, double range) {
            double lo=0, hi=range;
            for(int a=0;a<3;a++) {
                double d=dir.axis(a), e=eye.axis(a);
                if(Math.abs(d)<1e-14) { if(e<min(a)||e>max(a)) return Double.POSITIVE_INFINITY; }
                else {
                    double p=(min(a)-e)/d,q=(max(a)-e)/d;
                    lo=Math.max(lo,Math.min(p,q)); hi=Math.min(hi,Math.max(p,q));
                    if(lo>hi) return Double.POSITIVE_INFINITY;
                }
            }
            return lo;
        }
    }
    public record Rotation(float yaw, float pitch) {
        public Vec direction() {
            double y=Math.toRadians(yaw),p=Math.toRadians(pitch),c=Math.cos(p);
            return new Vec(-Math.sin(y)*c,-Math.sin(p),Math.cos(y)*c);
        }
    }
    public static Rotation aim(Vec eye, Vec hit) {
        Vec d=hit.sub(eye);
        return new Rotation((float)Math.toDegrees(Math.atan2(-d.x,d.z)),
            (float)Math.max(-90,Math.min(90,-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z))))));
    }
}
