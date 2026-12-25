package com.chadrack.tchadlychat;
import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
public class Favoris{
private static final String PREF="tchadly_favoris",CLE="liste";
public static JSONArray lire(Context c){
try{return new JSONArray(c.getSharedPreferences(PREF,Context.MODE_PRIVATE).getString(CLE,"[]"));}
catch(Exception e){return new JSONArray();}
}
public static boolean basculer(Context c,String id,String texte,String partenaire){
try{
JSONArray a=lire(c);
JSONArray n=new JSONArray();
boolean trouve=false;
for(int i=0;i<a.length();i++){
JSONObject o=a.getJSONObject(i);
if(id.equals(o.optString("id"))){trouve=true;continue;}
n.put(o);
}
if(!trouve){
JSONObject o=new JSONObject();
o.put("id",id);
o.put("texte",texte);
o.put("partenaire",partenaire==null?"":partenaire);
n.put(o);
}
c.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit().putString(CLE,n.toString()).apply();
return !trouve;
}catch(Exception e){return false;}
}
public static boolean retirer(Context c,String id){
try{
JSONArray a=lire(c);
JSONArray n=new JSONArray();
for(int i=0;i<a.length();i++){
JSONObject o=a.getJSONObject(i);
if(!id.equals(o.optString("id")))n.put(o);
}
c.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit().putString(CLE,n.toString()).apply();
return true;
}catch(Exception e){return false;}
}
}
