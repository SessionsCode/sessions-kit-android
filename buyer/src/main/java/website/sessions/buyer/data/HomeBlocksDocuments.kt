package website.sessions.buyer.data

/**
 * The home page's documents: the operator's configured blocks plus the live
 * records the carousels and reviews read (the shape of the iOS
 * `HomePublicPageQuery` / Go `BusinessPublicPageQuery`, extended with every
 * block kind the web `BusinessPublicPageQuery` renders), and the lead-capture
 * block's `SubscribeToMarketingEmails` mutation (web's
 * `SubscribeToMarketingEmailsMutation.graphql`).
 *
 * The `showtimes` block's productions come from [ShowtimeDocuments], which the
 * existing showtimes section already loads.
 */
internal object HomeBlocksDocuments {
    const val PAGE_NAME = "HomeBlocksPage"
    val PAGE = """
        query HomeBlocksPage(${'$'}handle: String!) {
          services { mapBox { token } }
          # The businesses the viewer works at: the "Test mode" tag is for the
          # business's team only, as the web's public page shows it.
          me { businesses { id } }
          business(handle: ${'$'}handle) {
            id
            name
            localization { currency }
            contact { phone }
            emailMarketing { collecting descriptor }
            # The profile header's Example / Sample / Private / Test mode tag.
            kind
            stripe { paymentsMode testRecordClearing }
            channels {
              public {
                # `private`: the profile header's Private tag.
                privacy
                # Per-location pages: the switcher and block scopes.
                locationPages
                homePageBlocks {
                  id
                  kind
                  visible
                  staffIds
                  # The locations a block shows at on per-location pages; empty means everywhere.
                  locations { id }
                  hero {
                    textTheme
                    scrim
                    textBackdrop
                    align { x y }
                    headline
                    subheadline
                    background {
                      kind
                      image { url thumbhash aspectRatio brightness }
                      video {
                        url contentType aspectRatio
                        poster { url thumbhash aspectRatio brightness }
                      }
                    }
                    ctas { ...HomeBlocksCta }
                  }
                  staffCarousel { title columns items { id blurb } }
                  activityCarousel { title columns items { id blurb } }
                  schedule { defaultView }
                  reviews { title maxCount }
                  mediaCarousel {
                    title
                    items { image { url thumbhash aspectRatio } heading subheading linkKind linkValue }
                  }
                  linksGrid {
                    title
                    showSocialLinks
                    items { icon { url thumbhash } heading subheading url }
                  }
                  productsGrid {
                    title
                    headingStyle
                    items {
                      id name kind priceCents effectivePriceCents introOffer sessionCount
                      billingCycle { interval count }
                      minimumBillingIntervals
                      expiration { after { value unit } at }
                      soldOut
                      featuredImage { url thumbhash aspectRatio }
                    }
                    # Every intro offer, including those `items` drops for a
                    # buyer who has bought here before (listed, not buyable).
                    introOffers {
                      id name kind priceCents effectivePriceCents introOffer sessionCount
                      billingCycle { interval count }
                      minimumBillingIntervals
                      expiration { after { value unit } at }
                      soldOut
                      featuredImage { url thumbhash aspectRatio }
                    }
                    # The section headings' photos, in section order (the price board).
                    sectionImages { url thumbhash aspectRatio }
                  }
                  richText {
                    title body imageSide
                    image { url thumbhash aspectRatio }
                    cta { ...HomeBlocksCta }
                  }
                  callToAction { heading body countdownTo cta { ...HomeBlocksCta } }
                  faq { title items { question answer } }
                  location {
                    title blurb showMap
                    # False: shows the primary by default, and follows the selected location.
                    pinned
                    location {
                      id name address latitude longitude description
                      hours { day ranges { open close } }
                    }
                  }
                  leadCapture { title body buttonLabel successMessage }
                  video {
                    title caption embedUrl
                    video { url contentType aspectRatio poster { url thumbhash aspectRatio } }
                  }
                  stats { title items { value label } }
                  goal { heading subheading target current unitLabel showPercent }
                  logoStrip { title items { url label image { url thumbhash aspectRatio } } }
                  featuredLeague {
                    title blurb showStandings
                    league {
                      id name description startDate endDate registrationOpen
                      registrationClosesAt spotsRemaining
                      standings { teamName rank wins losses draws played points }
                    }
                  }
                  challengeLeaderboard {
                    title maxCount
                    challenge {
                      ...HomeBlocksChallengeCard
                      entries { rank displayName completedSessionCount completed anonymous isViewer }
                    }
                  }
                  highlights { layout }
                  amenities { layout }
                  challengesList {
                    title maxCount
                    items {
                      id name description startAt endAt sessionCount registrationCount
                      accentColor secondaryColor coverImage { url thumbhash aspectRatio }
                    }
                  }
                  pricingTable {
                    title
                    columns {
                      id name kind priceCents effectivePriceCents introOffer sessionCount
                      billingCycle { interval count }
                      expiration { after { value unit } at }
                      highlight blurb
                    }
                    features { label cells { included text } }
                  }
                  instagramFeed { title layout username items { permalink caption image { url thumbhash } } }
                  featuredSession { ...HomeBlocksFeaturedEvent }
                  featuredActivity { ...HomeBlocksFeaturedEvent }
                }
              }
            }
            staffMembers(first: 100) {
              nodes { id name { full } bio profileImage { url thumbhash } }
            }
            activities(first: 100) {
              nodes { id name description coverImage { url thumbhash } }
            }
            reviewSummary { count average }
            reviews(first: 20) { nodes { id rating body author { name avatar { url } } response { body } } }
            metadata { name values }
            # The highlights, amenities and locations blocks, and the footer's
            # public page, calendar and policy links (what the retired About page showed).
            highlights
            amenities
            url { go }
            calendar { url googleUrl }
            policies { blocks { id builtInKind customLabel slug mode visible url } }
            locations(first: 100) {
              nodes {
                id name slug isPrimary address addressStreet addressCity
                latitude longitude description
                hours { day ranges { open close } }
              }
            }
          }
        }

        fragment HomeBlocksCta on HeroCta { label variant targetKind targetValue }

        fragment HomeBlocksFeaturedEvent on FeaturedEventBlockConfig {
          title blurb sessionId activityId
          event {
            id name type synopsis
            poster { url thumbhash aspectRatio }
            coverImage { url thumbhash }
            runStartDate runEndDate venueName
            metadata { name values }
            minPriceCents maxPriceCents minPriceSetSize upcomingShowtimeCount
            showtimes { id startAt endAt spotsRemaining availability soldOut sellsTickets metadata { name values } }
          }
        }

        fragment HomeBlocksChallengeCard on HomeBlockChallenge {
          id name description startAt endAt sessionCount registrationCount
          accentColor secondaryColor coverImage { url thumbhash aspectRatio }
        }
    """

    const val SUBSCRIBE_NAME = "SubscribeToMarketingEmails"
    val SUBSCRIBE = """
        mutation SubscribeToMarketingEmails(
          ${'$'}email: String!
          ${'$'}name: String
          ${'$'}botChallengeToken: String
        ) {
          subscribeToMarketingEmails(
            email: ${'$'}email
            name: ${'$'}name
            botChallengeToken: ${'$'}botChallengeToken
          ) {
            subscribed
            errors { field message }
          }
        }
    """
}
