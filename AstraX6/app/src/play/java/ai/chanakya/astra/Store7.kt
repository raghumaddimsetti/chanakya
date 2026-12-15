package ai.chanakya.astra

import android.app.Activity
import android.widget.Toast
import com.android.billingclient.api.*

class Store7(private val a: Activity, private val verify: (String) -> Unit) {
  val origin = a.getString(R.string.account_origin)

  private fun say(text: String) {
    a.runOnUiThread { if (!a.isDestroyed) Toast.makeText(a, text, Toast.LENGTH_LONG).show() }
  }

  private fun result(r: BillingResult, list: List<Purchase>?) {
    if (r.responseCode != 0) {
      say("Play request cancelled or unavailable")
      return
    }
    val p = list?.firstOrNull { "astra_plus" in it.products }
    if (p == null) say("No Astra Plus purchase found")
    else if (p.purchaseState == Purchase.PurchaseState.PURCHASED) verify(p.purchaseToken)
    else say("Payment pending. Restore after completion.")
  }

  private val client =
      BillingClient.newBuilder(a)
          .setListener { r, l -> result(r, l) }
          .enablePendingPurchases(
              PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
          .enableAutoServiceReconnection()
          .build()

  fun start(uid: String, buy: Boolean) {
    if (client.isReady) {
      query(uid, buy)
      return
    }
    client.startConnection(
        object : BillingClientStateListener {
          override fun onBillingSetupFinished(r: BillingResult) {
            if (r.responseCode == 0) query(uid, buy) else say("Play unavailable")
          }

          override fun onBillingServiceDisconnected() {
            say("Play disconnected. Please retry.")
          }
        })
  }

  private fun query(uid: String, buy: Boolean) {
    val type = BillingClient.ProductType.SUBS
    if (!buy) {
      client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(type).build()) {
          r,
          l ->
        result(r, l)
      }
      return
    }
    val item =
        QueryProductDetailsParams.Product.newBuilder()
            .setProductId("astra_plus")
            .setProductType(type)
            .build()
    client.queryProductDetailsAsync(
        QueryProductDetailsParams.newBuilder().setProductList(listOf(item)).build()) { r, list ->
          val p = list.productDetailsList.firstOrNull()
          val offers =
              p?.subscriptionOfferDetails.orEmpty().filter {
                it.basePlanId in listOf("monthly", "student", "family", "business") &&
                    it.offerId == null &&
                    it.pricingPhases.pricingPhaseList.lastOrNull()?.billingPeriod == "P1M"
              }
          if (r.responseCode != 0 || p == null || offers.isEmpty()) {
            say("No monthly plan available")
            return@queryProductDetailsAsync
          }
          a.runOnUiThread {
            if (!a.isFinishing && !a.isDestroyed)
                android.app.AlertDialog.Builder(a)
                    .setTitle("Plus • single account plans")
                    .setItems(
                        offers
                            .map {
                              it.basePlanId +
                                  "   " +
                                  it.pricingPhases.pricingPhaseList.last().formattedPrice +
                                  " / month"
                            }
                            .toTypedArray()) { _, index ->
                          val offer = offers[index]
                          val price = offer.pricingPhases.pricingPhaseList.last().formattedPrice
                          a.runOnUiThread {
                            if (a.isFinishing || a.isDestroyed) return@runOnUiThread
                            android.app.AlertDialog.Builder(a)
                                .setTitle("Astra Plus • " + offer.basePlanId)
                                .setMessage(
                                    "Second encrypted backup slot • " +
                                        price +
                                        " per month. Renews automatically until cancelled in Google Play. No bundled Gemini usage.")
                                .setNegativeButton("Cancel", null)
                                .setPositiveButton("Review in Play") { _, _ ->
                                  val details =
                                      BillingFlowParams.ProductDetailsParams.newBuilder()
                                          .setProductDetails(p)
                                          .setOfferToken(offer.offerToken)
                                          .build()
                                  val params =
                                      BillingFlowParams.newBuilder()
                                          .setObfuscatedAccountId(uid)
                                          .setProductDetailsParamsList(listOf(details))
                                          .build()
                                  if (client.launchBillingFlow(a, params).responseCode != 0)
                                      say("Play checkout unavailable")
                                }
                                .show()
                          }
                        }
                    .setNegativeButton("Cancel", null)
                    .show()
          }
        }
  }

  fun close() {
    client.endConnection()
  }
}
