package com.chadrack.tchadlychat;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
public class CallOverlay{
private static WindowManager wm;
private static LinearLayout vue;
private static TextView chrono;
private static long debut=0L;
private static final Handler h=new Handler(Looper.getMainLooper());
private static final Runnable tick=new Runnable(){
@Override public void run(){
if(vue==null||chrono==null)return;
long s=(System.currentTimeMillis()-debut)/1000L;
chrono.setText(String.format(java.util.Locale.ROOT,"%02d:%02d",s/60L,s%60L));
h.postDelayed(this,1000L);
}
};
public static boolean peut(Context c){
return Settings.canDrawOverlays(c);
}
public static void afficher(final Context c,String nom,long debutMs){
if(vue!=null||!peut(c))return;
try{
wm=(WindowManager)c.getApplicationContext().getSystemService(Context.WINDOW_SERVICE);
debut=debutMs>0?debutMs:System.currentTimeMillis();
vue=new LinearLayout(c);
vue.setOrientation(LinearLayout.VERTICAL);
vue.setPadding(dp(c,12),dp(c,10),dp(c,12),dp(c,10));
GradientDrawable f=new GradientDrawable();
f.setCornerRadius(dp(c,16));
f.setColor(Color.rgb(20,26,44));
f.setStroke(dp(c,2),Color.rgb(40,220,110));
vue.setBackground(f);
TextView nomV=new TextView(c);
nomV.setText(nom);
nomV.setTextColor(Color.WHITE);
nomV.setTextSize(14);
nomV.setTypeface(null,Typeface.BOLD);
vue.addView(nomV);
chrono=new TextView(c);
chrono.setText("00:00");
chrono.setTextColor(Color.rgb(40,220,110));
chrono.setTextSize(13);
vue.addView(chrono);
LinearLayout ligne=new LinearLayout(c);
ligne.setOrientation(LinearLayout.HORIZONTAL);
ligne.addView(bouton(c,"🎤",Color.rgb(40,48,70),v->CallActivity.basculerMuetDepuisOverlay()));
ligne.addView(bouton(c,"📞",Color.rgb(230,40,50),v->CallActivity.raccrocherDepuisOverlay()));
vue.addView(ligne);
vue.setOnClickListener(v->{
Intent i=new Intent(c,CallActivity.class);
i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
c.startActivity(i);
});
int type=Build.VERSION.SDK_INT>=26?WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY:WindowManager.LayoutParams.TYPE_PHONE;
WindowManager.LayoutParams lp=new WindowManager.LayoutParams(
WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.WRAP_CONTENT,type,
WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
lp.gravity=Gravity.TOP|Gravity.END;
lp.x=dp(c,12);
lp.y=dp(c,120);
wm.addView(vue,lp);
h.removeCallbacks(tick);
h.post(tick);
}catch(Exception e){
vue=null;
}
}
public static void cacher(){
h.removeCallbacks(tick);
if(vue!=null&&wm!=null){
try{wm.removeView(vue);}catch(Exception ignored){}
}
vue=null;
chrono=null;
}
private static TextView bouton(Context c,String t,int couleur,View.OnClickListener l){
TextView b=new TextView(c);
b.setText(t);
b.setTextSize(15);
b.setGravity(Gravity.CENTER);
GradientDrawable g=new GradientDrawable();
g.setShape(GradientDrawable.OVAL);
g.setColor(couleur);
b.setBackground(g);
b.setOnClickListener(l);
LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(c,40),dp(c,40));
p.setMargins(dp(c,4),dp(c,6),dp(c,4),0);
b.setLayoutParams(p);
return b;
}
private static int dp(Context c,int v){
return(int)(v*c.getResources().getDisplayMetrics().density+0.5f);
}
public static boolean enCours(){
return vue!=null;
}
public static void revenir(Context c){
Intent i=new Intent(c,CallActivity.class);
i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
c.startActivity(i);
cacher();
}
}
