package com.chadrack.tchadlychat;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import java.io.File;
public class Theme{
private static final String PREF="tchadly_theme",CLE="mode",TAILLE="taille",FOND_COUL="fond_couleur",FOND_IMG="fond_image";
private static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREF,Context.MODE_PRIVATE);}
public static boolean estClair(Context c){return clairEffectif(c);}
public static void definir(Context c,boolean clair){prefs(c).edit().putBoolean(CLE,clair).apply();}
public static int fond(Context c){return estClair(c)?Color.rgb(245,247,250):Color.rgb(12,16,26);}
public static int texte(Context c){return estClair(c)?Color.rgb(20,24,32):Color.WHITE;}
public static int echelle(Context c){return prefs(c).getInt(TAILLE,1);}
public static void definirTaille(Context c,int t){prefs(c).edit().putInt(TAILLE,t).apply();}
public static float facteur(Context c){int t=echelle(c);return t==0?0.85f:(t==2?1.25f:1f);}
public static int fondCouleur(Context c){return prefs(c).getInt(FOND_COUL,0);}
public static String fondImage(Context c){return prefs(c).getString(FOND_IMG,null);}
public static boolean fondPersonnalise(Context c){
String p=fondImage(c);
return fondCouleur(c)!=0||(p!=null&&new File(p).exists());
}
public static void sauvegarderFond(Context c,int couleur,String image){
prefs(c).edit().putInt(FOND_COUL,couleur).putString(FOND_IMG,image).apply();
}
public static Drawable drawableFond(Context c,String image,int couleur){
if(image!=null&&new File(image).exists()){
BitmapFactory.Options o=new BitmapFactory.Options();
o.inSampleSize=2;
Bitmap b=BitmapFactory.decodeFile(image,o);
if(b!=null)return new BitmapDrawable(c.getResources(),b);
}
if(couleur!=0)return new ColorDrawable(couleur);
return null;
}
public static void appliquerFond(Activity a){
Drawable d=drawableFond(a,fondImage(a),fondCouleur(a));
if(d==null)d=new ColorDrawable(fond(a));
a.getWindow().setBackgroundDrawable(d);
}
public static void appliquerApercu(Activity a,int couleur,String image){
Drawable d=drawableFond(a,image,couleur);
if(d==null)d=new ColorDrawable(fond(a));
a.getWindow().setBackgroundDrawable(d);
}
public static int modeAuto(Context c){return prefs(c).getInt("mode_auto",0);}
public static void definirModeAuto(Context c,int m){prefs(c).edit().putInt("mode_auto",m).apply();}
public static boolean clairEffectif(Context c){
int m=modeAuto(c);
if(m==1)return false;
if(m==2)return true;
int nuit=c.getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK;
return nuit!=android.content.res.Configuration.UI_MODE_NIGHT_YES;
}
public static int modeAuto(Context c){return prefs(c).getInt("mode_auto",0);}
public static void definirModeAuto(Context c,int m){prefs(c).edit().putInt("mode_auto",m).apply();}
public static boolean clairEffectif(Context c){
int m=modeAuto(c);
if(m==1)return false;
if(m==2)return true;
int nuit=c.getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK;
return nuit!=android.content.res.Configuration.UI_MODE_NIGHT_YES;
}
public static int modeAuto(Context c){return prefs(c).getInt("mode_auto",0);}
public static void definirModeAuto(Context c,int m){prefs(c).edit().putInt("mode_auto",m).apply();}
public static boolean clairEffectif(Context c){
int m=modeAuto(c);
if(m==1)return false;
if(m==2)return true;
int nuit=c.getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK;
return nuit!=android.content.res.Configuration.UI_MODE_NIGHT_YES;
}
}
