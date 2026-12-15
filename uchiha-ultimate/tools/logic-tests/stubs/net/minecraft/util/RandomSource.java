package net.minecraft.util; public interface RandomSource { int nextInt(int n); static RandomSource create(long seed){ java.util.Random r=new java.util.Random(seed); return n->r.nextInt(n);} }
