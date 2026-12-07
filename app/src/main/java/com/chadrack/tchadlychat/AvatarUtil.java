package com.chadrack.tchadlychat;import android.graphics.Bitmap;import android.graphics.Canvas;import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import java.util.Locale;
public class AvatarUtil{
public static Bitmap creer(String nom){
int taille=144;
Bitmap bmp=Bitmap.createBitmap(taille,taille,Bitmap.Config.ARGB_8888);
Canvas c=new Canvas(bmp);
String lettre=(nom==null||nom.trim().isEmpty())?"?":nom.trim().substring(0,1).toUpperCase(Locale.getDefault());
int[] couleurs={Color.rgb(46,180,95),Color.rgb(125,70,180),Color.rgb(30,120,200),Color.rgb(200,110,40),Color.rgb(180,60,90)};
int idx=Math.abs(nom==null?0:nom.hashCode())%couleurs.length;
Paint fond=new Paint(Paint.ANTI_ALIAS_FLAG);
fond.setColor(couleurs[idx]);
c.drawCircle(taille/2f,taille/2f,taille/2f,fond);Paint texte=new Paint(Paint.ANTI_ALIAS_FLAG);
texte.setColor(Color.WHITE);
texte.setTextSize(taille*0.5f);
texte.setTextAlign(Paint.Align.CENTER);
texte.setTypeface(Typeface.DEFAULT_BOLD);
Paint.FontMetrics fm=texte.getFontMetrics();
float y=taille/2f-(fm.ascent+fm.descent)/2f;
c.drawText(lettre,taille/2f,y,texte);
return bmp;
}
}
