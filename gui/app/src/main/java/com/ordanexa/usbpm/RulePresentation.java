package com.ordanexa.usbpm;

/** Display evidence conservatively; a setter receipt is never a verified handler state. */
final class RulePresentation {
    private RulePresentation(){}
    static String access(String observed,boolean snapshotAvailable){
        if(!snapshotAvailable)return "Unknown — no system snapshot";
        boolean allow=observed.contains("Persistent allow"),deny=observed.contains("Persistent deny");
        if(allow&&deny)return "Ambiguous — conflicting observed rules";
        if(allow)return "Persistent allow (system snapshot)";
        if(deny)return "Persistent deny (system snapshot)";
        if(observed.contains("Possible persistent rule"))return "Unknown — serial not verified";
        return "No persistent rule observed / unknown";
    }
    static String handlerReceipt(String op){
        if("block-launch".equals(op))return "Exclude command succeeded · local record, not system-verified";
        if("unblock-launch".equals(op))return "Remove exclusion command succeeded · local record, not system-verified";
        return "Unknown local command";
    }
}
