/// Reads the persisted pickup choice. An explicit null in the current field overrides the legacy value.
func orderLineSkipsEcoBasketPickup(from fields: [String: Any]) -> Bool {
    let savedPickupOption = fields["ecoBasketOptionAtOrder"] ?? fields["ecoBasketOption"]
    return (savedPickupOption as? String) == ecoBasketOptionNoPickup
}
