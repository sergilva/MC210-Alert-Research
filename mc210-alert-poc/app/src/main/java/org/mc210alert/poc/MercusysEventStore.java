package org.mc210alert.poc;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;
public final class MercusysEventStore {
 public static final int TYPE_MOTION=1, TYPE_PERSON=2;
 public enum Result { NEW_EVENT, UPGRADED_EVENT, DUPLICATE }
 private static final String PREFS="mc210_event_index",KEY="events";
 private static final int MAX=200;
 private static final long RETENTION=7L*24L*60L*60L;
 private MercusysEventStore(){}
 public static synchronized Result record(Context c,long epoch,int type){
  if(c==null||epoch<=0||(type!=TYPE_MOTION&&type!=TYPE_PERSON))throw new IllegalArgumentException("Invalid event record");
  SharedPreferences p=c.getSharedPreferences(PREFS,Context.MODE_PRIVATE);
  TreeMap<Long,Integer> map=read(p.getString(KEY,"[]"));
  int old=map.containsKey(epoch)?map.get(epoch):0;
  if((old&type)!=0)return Result.DUPLICATE;
  Result result=old==0?Result.NEW_EVENT:Result.UPGRADED_EVENT;map.put(epoch,old|type);
  long cutoff=System.currentTimeMillis()/1000L-RETENTION;
  Iterator<Long> it=map.keySet().iterator();while(it.hasNext())if(it.next()<cutoff)it.remove();
  while(map.size()>MAX)map.pollFirstEntry();
  JSONArray out=new JSONArray();
  for(Map.Entry<Long,Integer> e:map.entrySet()){JSONObject o=new JSONObject();try{o.put("time",e.getKey());o.put("types",e.getValue());out.put(o);}catch(JSONException ignored){}}
  p.edit().putString(KEY,out.toString()).apply();return result;
 }
 public static synchronized boolean hasPersonEvent(Context c,long epoch){
  if(c==null||epoch<=0)return false;Integer mask=read(c.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getString(KEY,"[]")).get(epoch);
  return mask!=null&&(mask&TYPE_PERSON)!=0;
 }
 private static TreeMap<Long,Integer> read(String raw){
  TreeMap<Long,Integer> map=new TreeMap<>();try{JSONArray a=new JSONArray(raw);for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o==null)continue;long t=o.optLong("time",-1);int m=o.optInt("types",0);if(t>0&&(m&3)!=0)map.put(t,m&3);}}catch(JSONException ignored){}return map;
 }
}
