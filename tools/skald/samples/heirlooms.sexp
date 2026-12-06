(package exile.heirlooms 1.0)
(use exile.realm)
(quest lost_heirloom on lead HEIRLOOM_LOST
  (cast
    (role patron lead.patron)
    (role prize lead.prize)
    (role place lead.place)
    (role home lead.home optional)
    (role site lead.site optional))
  (beat setup
    (cue letter patron player story.recovery.setup patron prize)
    (goal talk patron))
  (beat complication
    (goal read site when cast site)
    (goal reach place)
    (goal recover prize))
  (choose
    (road return
      (goal deliver patron HEIRLOOM prize)
      (deed ARTIFACT_RETURNED prize patron.house)
      (coin home when cast home)
      (gain patron.house)
      (title CHAMPION patron.house))
    (road keep
      (goal recover prize)
      (deed ARTIFACT_KEPT prize)
      (heirloom prize)
      (loss patron.house)))
  (lapse after 12d))
(quest taken_heirloom on lead HEIRLOOM_TAKEN
  (cast
    (role patron lead.patron)
    (role rival lead.rival)
    (role prize lead.prize)
    (role place lead.place))
  (beat setup
    (goal talk patron))
  (beat complication
    (goal find rival))
  (choose
    (road steal
      (goal reach place)
      (goal take prize)
      (deed ARTIFACT_RETURNED prize patron.house)
      (gain patron.house)
      (title CHAMPION patron.house)
      (loss rival.house))
    (road ransom
      (goal talk rival)
      (goal deliver rival ENVOY_OFFER)
      (deed ARTIFACT_RANSOMED prize patron.house)
      (gain patron.house)
      (gain rival.house)))
  (lapse after 12d))
(trigger bad_harvest on season.turn
  (when unrest town >= 60)
  (when harvest_failed town is no)
  (limit town 1 per year)
  (cue rumour town rumour.bad_harvest town))
