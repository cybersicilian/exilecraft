import unittest
from cloud import BUCKET,check_owner,private,config


class CloudGuard(unittest.TestCase):
    def test_owner(self):
        pin={"email":"fixture@gmail.com","account_id":"a"*32,"mode":"microsoft",
             "client":"00000000-aaaa-aaaa-aaaa-000000000000"}
        account={"name":"fixture@gmail.com's Account","id":"a"*32}
        user={"email":"fixture@gmail.com","verified":True}
        check_owner(pin,user,account)
        self.assertEqual(config(pin,"local")["account_id"],account["id"])
        for other in ({"name":"TPD"},{"name":"Ten Point Data"},{"id":"b"*32}):
            with self.assertRaises(PermissionError):
                check_owner(pin,user,account|other)
        for other in ({"email":"unrelated@gmail.com"},{"email":"user@tpd.ai"},{"verified":False}):
            with self.assertRaises(PermissionError):
                check_owner(pin,user|other,account)

    def test_oauth_membership_and_locked_mode(self):
        pin={"email":"fixture@gmail.com","account_id":"a"*32,"mode":"locked","client":None}
        account={"name":"fixture@gmail.com's Account","id":"a"*32}
        user={"email":pin["email"],"suspended":False}
        member={"status":"accepted","account":account}
        check_owner(pin,user,account,[member])
        check_owner(pin|{"mode":"launcher"},user,account,[member])
        self.assertEqual(config(pin,"local")["vars"]["MS_CLIENT_ID"],"")
        for bad in [[],[member|{"status":"pending"}],[member|{"account":account|{"id":"b"*32}}]]:
            with self.assertRaises(PermissionError):
                check_owner(pin,user,account,bad)
        for extra in [{"verified":False},{"suspended":True},{"email":"wrong@gmail.com"}]:
            with self.assertRaises(PermissionError):
                check_owner(pin,user|extra,account,[member])
        with self.assertRaises(ValueError):
            check_owner(pin|{"mode":"microsoft"},user,account,[member])

    def test_public_host(self):
        pin=dict(mode="launcher",client=None,account_id="a"*32)
        self.assertNotIn("routes",config(pin,"db"))
        public=pin|dict(public_host="mc.iancaltabiano.com",zone_id="f"*32)
        cfg=config(public,"db")
        self.assertEqual(cfg["routes"],[dict(pattern="mc.iancaltabiano.com/*",zone_id="f"*32)])
        self.assertTrue(cfg["workers_dev"])
        self.assertNotIn("WEBSITE_ENABLED",cfg["vars"])
        enabled=public|dict(server_channel="nightly",website_sign_in=True)
        self.assertEqual(config(enabled,"db")["vars"]["WEBSITE_ENABLED"],"1")
        for bad in (dict(public_host=None),dict(mode="minecraft"),dict(server_channel="beta")):
            with self.assertRaises(ValueError):
                config(enabled|bad,"db")
        for change in (dict(zone_id=""),dict(public_host="*.iancaltabiano.com")):
            with self.assertRaises(ValueError):
                config(public|change,"db")

    def test_public_access(self):
        bucket={"name":BUCKET,"storage_class":"Standard"}
        private(bucket,{"enabled":False},{"domains":[]})
        for b,m,d in [(bucket,True,[]),(bucket,False,["public.invalid"]),
                      (bucket|{"storage_class":"InfrequentAccess"},False,[])]:
            with self.assertRaises(PermissionError):
                private(b,{"enabled":m},{"domains":d})


if __name__=="__main__":
    unittest.main()
