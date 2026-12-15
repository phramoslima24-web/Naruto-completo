package net.minecraft.nbt; import java.util.*;
public class CompoundTag implements Tag { final Map<String,Object> m=new LinkedHashMap<>();
 public void putString(String k,String v){m.put(k,v);} public String getString(String k){Object o=m.get(k);return o instanceof String s?s:"";}
 public void putInt(String k,int v){m.put(k,v);} public int getInt(String k){Object o=m.get(k);return o instanceof Integer i?i:0;}
 public void putBoolean(String k,boolean v){m.put(k,v);} public boolean getBoolean(String k){Object o=m.get(k);return o instanceof Boolean b&&b;}
 public void put(String k,Tag t){m.put(k,t);} public CompoundTag getCompound(String k){Object o=m.get(k);return o instanceof CompoundTag c?c:new CompoundTag();}
 public ListTag getList(String k,int t){Object o=m.get(k);return o instanceof ListTag l?l:new ListTag();}
 @Override public String toString(){return new java.util.TreeMap<>(m).toString();}
 public boolean contains(String k){return m.containsKey(k);} public boolean contains(String k,int t){return m.containsKey(k);} }
