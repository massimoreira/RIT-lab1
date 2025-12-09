/**
 * Redes Integradas de Telecomunicacoes
 * MEEC/MIEEC/MERSIM 2025/2026
 *
 * RoutingProcess.java
 *
 * Holds the routing algorithm and the routing calculation for a single area
 *
 * @author  Luis Bernardo
 */

package router;

import java.awt.List;
import java.awt.event.ActionEvent;
import java.io.IOException;
import java.net.DatagramPacket;
import java.util.concurrent.ConcurrentHashMap;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Map;


/**
 * Stores Routing information for each area
 */
public class RoutingProcess {    

    /**
     * Constructor; receives the configuration parameters from the main Routing process
     * @param route         Routing process
     * @param win           main window
     * @param neig          neighbor list
     * @param area          local area
     * @param period        ROUTE period (s)
     */
    public RoutingProcess(Routing route, Router win, NeighbourList neig, char area, int period /*s*/) {
        this.area = area;
        this.map = new ConcurrentHashMap<>();
        this.route = route;
        this.win = win;
        this.rtab = new RoutingTable();
        this.timer_announce = null;
        this.route_seq = 1;
        this.period = period;
    }

    
    /**
     * Handles the reception of a ROUTE packet
     * @param sender packet sender
     * @param seq    sequence number
     * @param TTL    Time To Live
     * @param vec   Entry vector received
     */
    public void process_ROUTE(char sender, int seq, int TTL, Entry[] vec) {
        if (map == null) {
            // map is not initialized to receive the ROUTE information
            return;
        }

        //win.Log("RoutingProcess.process_ROUTE not yet implemented\n");
        
        // TASK 1b - complete this function
        // This function must update the RouterInfo object with the info received.
        //
        // If a valid RouterInfo object already exists in map, it must be updated using the update_vec method
        // Note that some tests must be performed before replacing existing 
        // information with the new one (is it valid? its it newer? ...)
        // 
        // If it does not exist, the code must create a new RouterInfo object ...
        //    RouterInfo pt = new RouterInfo(win, sender, area, seq, TTL, vec);
        // ... and place it in the corresponding list ...
        //    map.put(sender, pt);    // Stores the information in the list

        if (TTL == 0 || vec == null) 
            return;
        
        RouterInfo aux = map.get(sender);

        if (aux == null) {
            RouterInfo pt = new RouterInfo(win, sender, area, seq, TTL, vec);
            map.put(sender,pt);
        }

        else if (seq > aux.seq || !aux.vec_valid()) {
            aux.update_vec(vec, seq, TTL);
        }

        
    }

    
    /**
     * Get the Routing table contents
     * @return the Routing table
     */
    public RoutingTable get_routing_table() {
        return rtab;
    }

    
    /**
     * Run the Dijkstra algorithm, setting the Routing table in main_rtab variable
     */
    public void run_dijkstra() {

        // Create a local "empty" routing table
        rtab= new RoutingTable();

        // Load an initial routing table with the local node and neighbors
        rtab = route.local_route_table(area);

        // Run Dijkstra algorithm        
        
        //win.Log("RoutingProcess.run_dijkstra not implemented yet\n");
        
        // TASK 1c - complete this function
        // Place here the code to implement the Dijkstra algorithm directly over
        //   the rtab object
        
        // Read carefully the pages 370-373 of Computer Networks 6th edition
        // to understand how it can be done
        // You must adapt it to the new data structures used here
        // RouteEntry class includes a "_final" flag to support the iterative selection process
        // Auxiliary functions can be used to ease the programming (e.g. to get the next selected router ) 
        // Remember that there is a maximum distance allowed (Router.MAX_DISTANCE)!


        rtab.get_RouteEntry(route.local_name()).set_final();

        // Save the shortest entry
        RouteEntry shortestEntry;

        do {
            // Initializes it to have a initial distance
            // Destiny is irrelevant now
            shortestEntry = new RouteEntry(' ');
            shortestEntry.dist = Router.MAX_DISTANCE;

            // Get the nearest entry from Routing Table that has not been searched
            for (RouteEntry entry: rtab.get_routeset()) {
                if (entry.is_final())
                    continue;
                if (entry.dist < shortestEntry.dist)
                    shortestEntry = entry;
            }

            // If all entries are final, end loop
            if (shortestEntry.dist == Router.MAX_DISTANCE)
                break;

            shortestEntry.set_final();
            // See if there is a RouterInfo received regarding "entry"
            RouterInfo ri = map.get(shortestEntry.dest);
            if (ri == null || !ri.vec_valid())
                continue;

            // Goes through all entries from this RouteEntry
            for (Entry neighbor: ri.vec) {
                // It cannot be a entry that is already final in our list
                RouteEntry rt = rtab.get_RouteEntry(neighbor.dest);
                if (rt == null ? false : rt.is_final())
                    continue;

                // Creates a new RouteEntry to insert into RoutingTable
                RouteEntry re = new RouteEntry (neighbor, shortestEntry.next_hop, shortestEntry.next_hop_area);
                re.dest = neighbor.dest;
                re.dist = neighbor.dist + shortestEntry.dist;

                // It cannot surpass the maximum distance
                if (re.dist >= Router.MAX_DISTANCE)
                    continue;

                // If it is the best route avaiable, then replace it
                if (rt == null ? true : re.dist < rtab.get_RouteEntry(re.dest).dist)
                    rtab.add_route(re);

            }

        } while (true);
        
    }

    
    /**
     * Send a ROUTE packet with neighbours' information
     * @return true if successful, false otherwise
     */
    public boolean send_local_ROUTE() {
        win.Log("send_local_ROUTE(" + area + ")\n");

        //
        Entry[] vec = route.local_vec(area);
        if (vec == null) { // No vector
            return false;
        }

        DatagramPacket dp = route.make_ROUTE_packet(route.local_name(), area, route_seq++, vec);
        try {
            route.mdaemon.send_packet(dp);
            win.ROUTE_snt++;
            win.ROUTE_loc++;
            return true;
        } catch (IOException e) {
            win.Log("Error sending ROUTE: " + e + "\n");
            return false;
        }
    }


    /**
     * Handle timer event - update Routing table and send ROUTE
     */
    public void update_routing_table() {
        run_dijkstra();
        win.Dijkstra_cnt++;

        // Send local ROUTE packet within the area
        send_local_ROUTE();
        
        // Signal main routing object that this area's routing table was calculated
        route.area_tab_calculated(area);
    }


    /**
     * Launches timer responsible for sending periodic ROUTE packets to
     * neighbours
     */
    public void start_announce_timer() {
        // win.Log("RoutingProcess.start_announce_timer not implemented yet\n");
        // TASK 1a - complete this function
        // Start here the implementation of the router project
        // ...
        // The timer should run the update_routing_table() function!

        timer_announce = new javax.swing.Timer(period * 1000, (ActionEvent evt) -> {

            update_routing_table();
            
        });
        // Start the timer object here ...
        timer_announce.start();
    }

    
    /**
     * Stops the timer responsible for sending periodic distance packets to
     * neighbours
     */
    public void stop_announce_timer() {
        if (timer_announce != null) {
            timer_announce.stop();
            timer_announce = null;
        }
    }

    
    /***************************************************************************
     *              Variables
     */

    /** Routing Table */
    private RoutingTable rtab;

    /** area of the Routing process */
    public char area;
    /** List of routers with the ROUTE packets' information received (RouterInfo) */
    public ConcurrentHashMap<Character, RouterInfo> map;
    /** Sequence number of the next ROUTE packet to be sent */
    private int route_seq;
    /** Timer object that sends ROUTE packets */
    private javax.swing.Timer timer_announce;

    /** Routing object that coordinates multiple areas */
    private final Routing route;
    /** Main window object with the GUI */
    private final Router win;
    /** ROUTE packet's transmission period (s) */
    private final int period;

}
