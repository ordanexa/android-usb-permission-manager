package com.ordanexa.usbpm;
import org.junit.Test;
import static org.junit.Assert.*;
public class RulePresentationTest {
    @Test public void accessEvidence(){
        assertEquals("Persistent deny (system snapshot)",RulePresentation.access("Persistent deny · Current attach grant",true));
        assertEquals("Unknown — no system snapshot",RulePresentation.access("Persistent allow",false));
        assertEquals("Ambiguous — conflicting observed rules",RulePresentation.access("Persistent allow · Persistent deny",true));
        assertEquals("Unknown — serial not verified",RulePresentation.access("Possible persistent rule (serial not verified)",true));
        assertEquals("No persistent rule observed / unknown",RulePresentation.access("Default handler",true));
    }
    @Test public void handlerHistoryIsNotReadback(){
        assertTrue(RulePresentation.handlerReceipt("block-launch").contains("not system-verified"));
        assertTrue(RulePresentation.handlerReceipt("unblock-launch").contains("not system-verified"));
        assertEquals("Unknown local command",RulePresentation.handlerReceipt("grant"));
    }
}
