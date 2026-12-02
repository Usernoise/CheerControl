import Foundation

@main
struct MappingTest {
    static func main() throws {
        var decoder=Decoder()
        func event(_ p:UInt32,_ u:UInt32,_ v:Int,_ relative:Bool=true)->String? {
            decoder.read(page:p,usage:u,value:v,relative:relative,minimum:0,maximum:1000)
        }
        precondition(event(1,0x38,1)=="wheel.up" && event(1,0x38,-1)=="wheel.down")
        precondition(event(9,1,1)==nil && event(9,1,0)=="primary.click" && event(9,1,0)==nil)
        for (movement,result) in [(-15,"drag.up"),(18,"drag.down")] {
            precondition(event(9,1,1)==nil && event(1,0x31,movement)==nil)
            precondition(event(1,0x31,-movement)==nil && event(9,1,0)==result)
        }
        precondition(event(9,1,1)==nil && event(1,0x38,-1)=="wheel.down" && event(9,1,0)==nil)
        precondition(event(0x0c,0xe9,1)=="hid.12.233" && event(0x0c,0xe9,1)==nil && event(0x0c,0xe9,0)==nil)
        precondition(event(7,4,1)==nil && event(1,0x31,500)==nil)
        let a=RemoteInput(channel:"12:34:1:2",signal:"drag.up"),b=RemoteInput(channel:"12:34:1:2",signal:"drag.down")
        var config=Configuration()
        config.save(Assignment(input:a,action:.previous),part:.wheelUp)
        config.save(Assignment(input:b,action:.next),part:.wheelDown)
        config.profile="test.browser"
        config.save(Assignment(input:a,action:.volumeUp),part:.plus)
        var effective=config.effective("test.browser")
        precondition(effective["plus"]?.action == .volumeUp && effective["wheelUp"] == nil && effective["wheelDown"]?.action == .next)
        config.save(Assignment(input:a,action:.scrollUp),part:.wheelUp)
        effective=config.effective("test.browser")
        precondition(effective["plus"] == nil && effective["wheelUp"]?.action == .scrollUp)
        let roundTrip=try JSONDecoder().decode(Configuration.self,from:JSONEncoder().encode(config))
        precondition(roundTrip.effective("another.app")["wheelUp"]?.action == .previous)
        print("PASS: wheel, click, both drag directions, consumer key edges, profile inheritance, reassignment, persistence")
    }
}
