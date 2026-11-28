package com.ordanexa.usbpm;
import org.junit.Test;
import static org.junit.Assert.*;
public class UsbRulesTest {
    @Test public void balancedBlocksDoNotMixProfiles() {
        String dump="user_permissions=[\n  user_permissions={\n    user_id=0\n    device_persistent_permissions={\n      device={\n        vendor_id=13470\n        product_id=36\n      }\n      uid_permission={\n        uid=10462\n        is_granted=true\n      }\n    }\n  }\n  user_permissions={\n    user_id=150\n  }\n]\n";
        assertEquals(2,UsbRules.blocks(dump,"user_permissions").size());
        String owner=UsbRules.blocks(dump,"user_permissions").get(0);
        assertEquals("0",UsbRules.field(owner,"user_id"));
        String rule=UsbRules.blocks(owner,"device_persistent_permissions").get(0);
        assertEquals("10462",UsbRules.field(rule,"uid"));
        assertEquals("true",UsbRules.field(rule,"is_granted"));
        assertTrue(UsbRules.blocks(UsbRules.blocks(dump,"user_permissions").get(1),"device_persistent_permissions").isEmpty());
    }
    @Test public void classWildcardMatching() {
        assertTrue(UsbRules.cls(3,-1,-1,3,1,2));
        assertFalse(UsbRules.cls(3,0,-1,3,1,2));
    }
    @Test public void incompleteBlockIsUnknown() {
        assertTrue(UsbRules.blocks("device={\n  vendor_id=1\n","device").isEmpty());
    }
}
