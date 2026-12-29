package lab.pocket;

import android.content.*;
import android.content.pm.*;
import android.speech.RecognitionService;
import android.speech.tts.TextToSpeech;
import java.util.List;

/** Narrow package visibility and fail closed if the approved services change. */
final class LocalVoice {
    static final String INPUT="org.darkdroid.voice", OUTPUT="app.grapheneos.speechservices";
    static final ComponentName MIC=new ComponentName(INPUT,INPUT+".VoiceService");
    private static final ComponentName SPEAKER=new ComponentName(OUTPUT,OUTPUT+".tts.TextToSpeechServiceImpl");

    private static boolean offline(PackageManager pm,ComponentName target,String action) {
        try {
            String pkg=target.getPackageName();
            PackageInfo info=pm.getPackageInfo(pkg,PackageManager.GET_PERMISSIONS);
            if(info.requestedPermissions!=null) for(String permission:info.requestedPermissions)
                if(android.Manifest.permission.INTERNET.equals(permission))return false;
            if(pm.checkPermission(android.Manifest.permission.INTERNET,pkg)==PackageManager.PERMISSION_GRANTED)return false;
            if(target.equals(SPEAKER) && (info.applicationInfo.flags&ApplicationInfo.FLAG_SYSTEM)==0)return false;
            List<ResolveInfo> matches=pm.queryIntentServices(new Intent(action).setPackage(pkg),0);
            if(matches.size()!=1)return false;
            ServiceInfo service=matches.get(0).serviceInfo;
            return service!=null && service.enabled && service.exported && service.applicationInfo.enabled
                && target.equals(new ComponentName(service.packageName,service.name));
        } catch(PackageManager.NameNotFoundException | RuntimeException unavailable) {return false;}
    }
    static boolean input(Context context) {
        return offline(context.getPackageManager(),MIC,RecognitionService.SERVICE_INTERFACE);
    }
    static boolean microphone(Context context) {
        return context.getPackageManager().checkPermission(android.Manifest.permission.RECORD_AUDIO,INPUT)
            ==PackageManager.PERMISSION_GRANTED;
    }
    static boolean output(Context context) {
        // Android TTS can fall back to another visible engine. Do not initialize
        // it when an alternative is visible, even if the preferred one is present.
        PackageManager pm=context.getPackageManager();
        String action=TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE;
        if(!offline(pm,SPEAKER,action))return false;
        try {
            List<ResolveInfo> engines=pm.queryIntentServices(new Intent(action),0);
            return engines.size()==1 && OUTPUT.equals(engines.get(0).serviceInfo.packageName);
        } catch(RuntimeException unavailable) {return false;}
    }
}
