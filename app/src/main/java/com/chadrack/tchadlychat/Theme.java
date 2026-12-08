package com.chadrack.tchadlychat;
import android.content.Context;
import android.graphics.Color;
public class Theme{
private static final String PREF="tchadly_theme",CLE="mode",TAILLE="taille";
public static boolean estClair(Context c){
return c.getSharedPreferences(PREF,Context.MODE_PRIVATE).getBoolean(CLE,false);
}
public static void definir(Context c,boolean clair){
c.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit().putBoolean(CLE,clair).apply();
}
public static int fond(Context c){return estClair(c)?Color.rgb(245,247,250):Color.rgb(12,16,26);}
public static int texte(Context c){return estClair(c)?Color.rgb(20,24,32):Color.WHITE;}
public static int echelle(Context c){
return c.getSharedPreferences(PREF,Context.MODE_PRIVATE).getInt(TAILLE,1);
}
public static void definirTaille(Context c,int t){
c.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit().putInt(TAILLE,t).apply();
}
public static float facteur(Context c){
int t=echelle(c);
return t==0?0.85f:(t==2?1.25f:1f);
}
}
